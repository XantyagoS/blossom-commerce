package com.blossom.commerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.blossom.commerce.dto.AddCartItemRequest;
import com.blossom.commerce.dto.CartResponse;
import com.blossom.commerce.dto.UpdateCartItemRequest;
import com.blossom.commerce.exception.InsufficientStockException;
import com.blossom.commerce.exception.ResourceNotFoundException;
import com.blossom.commerce.model.Cart;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.CartRepository;
import com.blossom.commerce.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    private static final UUID CART_ID = UUID.randomUUID();

    @Mock
    private CartRepository cartRepository;

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private CartService cartService;

    private Cart cart;
    private Product roses;

    @BeforeEach
    void setUp() {
        cart = new Cart();
        cart.setId(CART_ID);
        roses = product(1L, "Rosas", "10.00", 5);
    }

    @Test
    void createSavesEmptyCart() {
        when(cartRepository.save(any(Cart.class))).thenReturn(cart);

        CartResponse response = cartService.create();

        assertThat(response.id()).isEqualTo(CART_ID);
        assertThat(response.items()).isEmpty();
        assertThat(response.subtotal()).isEqualByComparingTo("0");
    }

    @Test
    void findByIdThrowsWhenCartMissing() {
        when(cartRepository.findWithItemsById(CART_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.findById(CART_ID)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void addItemCreatesLineAndComputesTotals() {
        givenCart();
        when(productRepository.findById(1L)).thenReturn(Optional.of(roses));

        CartResponse response = cartService.addItem(CART_ID, new AddCartItemRequest(1L, 2));

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).quantity()).isEqualTo(2);
        assertThat(response.items().get(0).lineTotal()).isEqualByComparingTo("20.00");
        assertThat(response.totalItems()).isEqualTo(2);
        assertThat(response.subtotal()).isEqualByComparingTo("20.00");
    }

    @Test
    void addExistingItemAccumulatesQuantity() {
        cart.addItem(roses, 2);
        givenCart();
        when(productRepository.findById(1L)).thenReturn(Optional.of(roses));

        CartResponse response = cartService.addItem(CART_ID, new AddCartItemRequest(1L, 3));

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).quantity()).isEqualTo(5);
    }

    @Test
    void addItemFailsWhenAccumulatedQuantityExceedsStock() {
        cart.addItem(roses, 4);
        when(cartRepository.findWithItemsById(CART_ID)).thenReturn(Optional.of(cart));
        when(productRepository.findById(1L)).thenReturn(Optional.of(roses));

        assertThatThrownBy(() -> cartService.addItem(CART_ID, new AddCartItemRequest(1L, 2)))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("disponible 5");
        assertThat(cart.getItems().get(0).getQuantity()).isEqualTo(4);
        verify(cartRepository, never()).saveAndFlush(any());
    }

    @Test
    void addItemFailsWhenProductMissing() {
        when(cartRepository.findWithItemsById(CART_ID)).thenReturn(Optional.of(cart));
        when(productRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addItem(CART_ID, new AddCartItemRequest(9L, 1)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Producto");
    }

    @Test
    void updateItemSetsQuantity() {
        cart.addItem(roses, 1);
        givenCart();

        CartResponse response = cartService.updateItem(CART_ID, 1L, new UpdateCartItemRequest(4));

        assertThat(response.items().get(0).quantity()).isEqualTo(4);
        assertThat(response.subtotal()).isEqualByComparingTo("40.00");
    }

    @Test
    void updateItemFailsWhenStockInsufficient() {
        cart.addItem(roses, 1);
        when(cartRepository.findWithItemsById(CART_ID)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> cartService.updateItem(CART_ID, 1L, new UpdateCartItemRequest(6)))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void updateItemFailsWhenProductNotInCart() {
        when(cartRepository.findWithItemsById(CART_ID)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> cartService.updateItem(CART_ID, 1L, new UpdateCartItemRequest(1)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("no está en el carrito");
    }

    @Test
    void removeItemDeletesLine() {
        cart.addItem(roses, 1);
        cart.addItem(product(2L, "Tulipanes", "5.00", 10), 2);
        givenCart();

        CartResponse response = cartService.removeItem(CART_ID, 1L);

        assertThat(response.items()).extracting(i -> i.productId()).containsExactly(2L);
        assertThat(response.subtotal()).isEqualByComparingTo("10.00");
    }

    @Test
    void clearEmptiesCart() {
        cart.addItem(roses, 1);
        givenCart();

        CartResponse response = cartService.clear(CART_ID);

        assertThat(response.items()).isEmpty();
        assertThat(response.totalItems()).isZero();
    }

    private void givenCart() {
        when(cartRepository.findWithItemsById(CART_ID)).thenReturn(Optional.of(cart));
        when(cartRepository.saveAndFlush(cart)).thenReturn(cart);
    }

    static Product product(Long id, String name, String price, int stock) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStock(stock);
        return product;
    }
}
