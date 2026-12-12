package com.blossom.commerce.service;

import static com.blossom.commerce.service.CartServiceTest.product;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.blossom.commerce.dto.CheckoutRequest;
import com.blossom.commerce.dto.OrderResponse;
import com.blossom.commerce.dto.PageResponse;
import com.blossom.commerce.exception.BusinessException;
import com.blossom.commerce.exception.InsufficientStockException;
import com.blossom.commerce.exception.ResourceNotFoundException;
import com.blossom.commerce.model.Cart;
import com.blossom.commerce.model.Order;
import com.blossom.commerce.model.OrderStatus;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.CartRepository;
import com.blossom.commerce.repository.OrderRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final UUID CART_ID = UUID.randomUUID();

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CartRepository cartRepository;

    @InjectMocks
    private OrderService orderService;

    private Cart cart;
    private Product roses;
    private Product tulips;

    @BeforeEach
    void setUp() {
        cart = new Cart();
        cart.setId(CART_ID);
        roses = product(1L, "Rosas", "10.00", 5);
        tulips = product(2L, "Tulipanes", "7.50", 3);
    }

    @Test
    void checkoutCreatesOrderDecrementsStockAndClearsCart() {
        cart.addItem(roses, 2);
        cart.addItem(tulips, 3);
        when(cartRepository.findWithItemsById(CART_ID)).thenReturn(Optional.of(cart));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order order = inv.getArgument(0);
            order.setId(10L);
            return order;
        });

        OrderResponse response = orderService.checkout(request());

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(response.customerEmail()).isEqualTo("ana@example.com");
        assertThat(response.items()).hasSize(2);
        assertThat(response.totalItems()).isEqualTo(5);
        assertThat(response.total()).isEqualByComparingTo("42.50");
        assertThat(roses.getStock()).isEqualTo(3);
        assertThat(tulips.getStock()).isZero();
        assertThat(cart.isEmpty()).isTrue();
    }

    @Test
    void checkoutFailsWhenCartMissing() {
        when(cartRepository.findWithItemsById(CART_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.checkout(request())).isInstanceOf(ResourceNotFoundException.class);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkoutFailsWhenCartEmpty() {
        when(cartRepository.findWithItemsById(CART_ID)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> orderService.checkout(request()))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus())
                        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkoutFailsWithoutTouchingStockWhenAnyItemLacksStock() {
        cart.addItem(roses, 2);
        cart.addItem(tulips, 3);
        tulips.setStock(1);
        when(cartRepository.findWithItemsById(CART_ID)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> orderService.checkout(request()))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Tulipanes");
        assertThat(roses.getStock()).isEqualTo(5);
        assertThat(tulips.getStock()).isEqualTo(1);
        assertThat(cart.getItems()).hasSize(2);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(orderRepository.findWithItemsById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.findById(5L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Pedido");
    }

    @Test
    void findAllFiltersByEmailWhenPresent() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(orderRepository.findByCustomerEmailIgnoreCase("ana@example.com", pageable))
                .thenReturn(new PageImpl<>(List.of(order(1L)), pageable, 1));

        PageResponse<OrderResponse> page = orderService.findAll(" ana@example.com ", pageable);

        assertThat(page.content()).extracting(OrderResponse::id).containsExactly(1L);
        verify(orderRepository, never()).findAll(any(PageRequest.class));
    }

    @Test
    void findAllWithoutEmailListsEverything() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(orderRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(order(1L), order(2L)), pageable, 2));

        PageResponse<OrderResponse> page = orderService.findAll(null, pageable);

        assertThat(page.totalElements()).isEqualTo(2);
    }

    private static CheckoutRequest request() {
        return new CheckoutRequest(CART_ID, " Ana ", " Ana@Example.com ", " Calle 1 # 2-3 ");
    }

    private static Order order(Long id) {
        Order order = new Order();
        order.setId(id);
        order.setCustomerName("Ana");
        order.setCustomerEmail("ana@example.com");
        order.setShippingAddress("Calle 1");
        return order;
    }
}
