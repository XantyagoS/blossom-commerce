package com.blossom.commerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.blossom.commerce.dto.AddCartItemRequest;
import com.blossom.commerce.dto.CartItemResponse;
import com.blossom.commerce.dto.CartResponse;
import com.blossom.commerce.dto.UpdateCartItemRequest;
import com.blossom.commerce.exception.BusinessException;
import com.blossom.commerce.exception.InsufficientStockException;
import com.blossom.commerce.exception.ResourceNotFoundException;
import com.blossom.commerce.model.Cart;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.model.Role;
import com.blossom.commerce.model.User;
import com.blossom.commerce.repository.CartRepository;
import com.blossom.commerce.repository.ProductRepository;
import com.blossom.commerce.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    private static final Long USER_ID = 7L;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    private CartService cartService;

    private User owner;
    private Cart cart;
    private Product diver;

    @BeforeEach
    void setUp() {
        cartService = new CartService(cartRepository, productRepository, userRepository);
        owner = user(USER_ID, "ana@example.com");
        cart = new Cart(owner);
        cart.setId(UUID.randomUUID());
        diver = product(1L, "Diver", 1_000L, 5);
    }

    @Test
    void getCartCreatesOneOnFirstUse() {
        when(cartRepository.findWithItemsByOwnerId(USER_ID)).thenReturn(Optional.empty());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(owner));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        CartResponse response = cartService.getCart(USER_ID);

        ArgumentCaptor<Cart> captor = ArgumentCaptor.forClass(Cart.class);
        verify(cartRepository).save(captor.capture());
        assertThat(captor.getValue().getOwner()).isSameAs(owner);
        assertThat(response.items()).isEmpty();
        assertThat(response.subtotal().amount()).isZero();
        assertThat(response.subtotal().currency()).isEqualTo("USD");
    }

    @Test
    void getCartReturnsExistingCart() {
        when(cartRepository.findWithItemsByOwnerId(USER_ID)).thenReturn(Optional.of(cart));

        assertThat(cartService.getCart(USER_ID).id()).isEqualTo(cart.getId());
        verify(cartRepository, never()).save(any());
    }

    @Test
    void getCartFailsWhenUserNoLongerExists() {
        when(cartRepository.findWithItemsByOwnerId(USER_ID)).thenReturn(Optional.empty());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.getCart(USER_ID))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void addItemCreatesLineAndComputesTotals() {
        givenCart();
        when(productRepository.findById(1L)).thenReturn(Optional.of(diver));

        CartResponse response = cartService.addItem(USER_ID, new AddCartItemRequest(1L, 2));

        assertThat(response.items()).hasSize(1);
        CartItemResponse line = response.items().get(0);
        assertThat(line.quantity()).isEqualTo(2);
        assertThat(line.unitPrice().amount()).isEqualTo(1_000L);
        assertThat(line.lineTotal().amount()).isEqualTo(2_000L);
        assertThat(response.totalItems()).isEqualTo(2);
        assertThat(response.subtotal().amount()).isEqualTo(2_000L);
    }

    @Test
    void addExistingItemAccumulatesQuantity() {
        cart.addItem(diver, 2);
        givenCart();
        when(productRepository.findById(1L)).thenReturn(Optional.of(diver));

        CartResponse response = cartService.addItem(USER_ID, new AddCartItemRequest(1L, 3));

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).quantity()).isEqualTo(5);
    }

    @Test
    void addItemFailsWhenAccumulatedQuantityExceedsStock() {
        cart.addItem(diver, 4);
        when(cartRepository.findWithItemsByOwnerId(USER_ID)).thenReturn(Optional.of(cart));
        when(productRepository.findById(1L)).thenReturn(Optional.of(diver));

        assertThatThrownBy(() -> cartService.addItem(USER_ID, new AddCartItemRequest(1L, 2)))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("available 5");
        assertThat(cart.getItems().get(0).getQuantity()).isEqualTo(4);
        verify(cartRepository, never()).saveAndFlush(any());
    }

    @Test
    void addItemFailsWhenProductMissing() {
        when(cartRepository.findWithItemsByOwnerId(USER_ID)).thenReturn(Optional.of(cart));
        when(productRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addItem(USER_ID, new AddCartItemRequest(9L, 1)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Product");
    }

    @Test
    void updateItemSetsQuantity() {
        cart.addItem(diver, 1);
        givenCart();

        CartResponse response = cartService.updateItem(USER_ID, 1L, new UpdateCartItemRequest(4));

        assertThat(response.items().get(0).quantity()).isEqualTo(4);
        assertThat(response.subtotal().amount()).isEqualTo(4_000L);
    }

    @Test
    void updateItemFailsWhenStockInsufficient() {
        cart.addItem(diver, 1);
        when(cartRepository.findWithItemsByOwnerId(USER_ID)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> cartService.updateItem(USER_ID, 1L, new UpdateCartItemRequest(6)))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void updateItemFailsWhenProductNotInCart() {
        when(cartRepository.findWithItemsByOwnerId(USER_ID)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> cartService.updateItem(USER_ID, 1L, new UpdateCartItemRequest(1)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("is not in the cart");
    }

    @Test
    void removeItemDeletesLine() {
        cart.addItem(diver, 1);
        cart.addItem(product(2L, "Chronograph", 500L, 10), 2);
        givenCart();

        CartResponse response = cartService.removeItem(USER_ID, 1L);

        assertThat(response.items()).extracting(CartItemResponse::productId).containsExactly(2L);
        assertThat(response.subtotal().amount()).isEqualTo(1_000L);
    }

    @Test
    void clearEmptiesCart() {
        cart.addItem(diver, 1);
        givenCart();

        CartResponse response = cartService.clear(USER_ID);

        assertThat(response.items()).isEmpty();
        assertThat(response.totalItems()).isZero();
    }

    private void givenCart() {
        when(cartRepository.findWithItemsByOwnerId(USER_ID)).thenReturn(Optional.of(cart));
        when(cartRepository.saveAndFlush(cart)).thenReturn(cart);
    }

    static User user(Long id, String email) {
        User user = new User("Ana", email, "hash", Role.CUSTOMER);
        user.setId(id);
        return user;
    }

    static Product product(Long id, String name, long price, int stock) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(price);
        product.setStock(stock);
        return product;
    }
}
