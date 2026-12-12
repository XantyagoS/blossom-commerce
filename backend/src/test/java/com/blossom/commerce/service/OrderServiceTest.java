package com.blossom.commerce.service;

import static com.blossom.commerce.service.CartServiceTest.product;
import static com.blossom.commerce.service.ProductServiceTest.USD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.blossom.commerce.dto.CheckoutRequest;
import com.blossom.commerce.dto.Money;
import com.blossom.commerce.dto.OrderResponse;
import com.blossom.commerce.dto.PageResponse;
import com.blossom.commerce.dto.PaymentRequest;
import com.blossom.commerce.exception.BusinessException;
import com.blossom.commerce.exception.InsufficientStockException;
import com.blossom.commerce.exception.ResourceNotFoundException;
import com.blossom.commerce.model.Cart;
import com.blossom.commerce.model.Order;
import com.blossom.commerce.model.OrderStatus;
import com.blossom.commerce.model.PaymentMethod;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.CartRepository;
import com.blossom.commerce.repository.OrderRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final UUID CART_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-12T10:00:00Z");

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CartRepository cartRepository;

    private OrderService orderService;

    private Cart cart;
    private Product diver;
    private Product chrono;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, cartRepository, USD, Clock.fixed(NOW, ZoneOffset.UTC));
        cart = new Cart();
        cart.setId(CART_ID);
        diver = product(1L, "Diver", 1_000L, 5);
        chrono = product(2L, "Chronograph", 750L, 3);
    }

    @Test
    void checkoutCreatesOrderDecrementsStockAndClearsCart() {
        cart.addItem(diver, 2);
        cart.addItem(chrono, 3);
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
        assertThat(response.total()).isEqualTo(new Money(4_250L, "USD", 2));
        assertThat(diver.getStock()).isEqualTo(3);
        assertThat(chrono.getStock()).isZero();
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
        cart.addItem(diver, 2);
        cart.addItem(chrono, 3);
        chrono.setStock(1);
        when(cartRepository.findWithItemsById(CART_ID)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> orderService.checkout(request()))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Chronograph");
        assertThat(diver.getStock()).isEqualTo(5);
        assertThat(chrono.getStock()).isEqualTo(1);
        assertThat(cart.getItems()).hasSize(2);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void payMovesCreatedOrderToPaid() {
        Order order = orderWithTotal(1L, diver, 2);
        when(orderRepository.findWithItemsById(1L)).thenReturn(Optional.of(order));
        when(orderRepository.saveAndFlush(order)).thenReturn(order);

        OrderResponse response = orderService.pay(1L, new PaymentRequest(PaymentMethod.CREDIT_CARD, 2_000L));

        assertThat(response.status()).isEqualTo(OrderStatus.PAID);
        assertThat(response.payment().method()).isEqualTo(PaymentMethod.CREDIT_CARD);
        assertThat(response.payment().reference()).matches("PAY-[0-9A-F]{16}");
        assertThat(response.payment().paidAt()).isEqualTo(NOW);
    }

    @Test
    void payFailsWhenAmountDoesNotMatchTotal() {
        Order order = orderWithTotal(1L, diver, 2);
        when(orderRepository.findWithItemsById(1L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.pay(1L, new PaymentRequest(PaymentMethod.CREDIT_CARD, 1_999L)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("does not match order total 2000")
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus())
                        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void payFailsWhenOrderAlreadyPaid() {
        Order order = orderWithTotal(1L, diver, 1);
        order.markPaid(PaymentMethod.BANK_TRANSFER, "PAY-1", NOW);
        when(orderRepository.findWithItemsById(1L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.pay(1L, new PaymentRequest(PaymentMethod.CREDIT_CARD, 1_000L)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("is PAID")
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void payFailsWhenOrderMissing() {
        when(orderRepository.findWithItemsById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.pay(1L, new PaymentRequest(PaymentMethod.CREDIT_CARD, 1L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(orderRepository.findWithItemsById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.findById(5L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Order");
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
        return new CheckoutRequest(CART_ID, " Ana ", " Ana@Example.com ", " 1 Main St ");
    }

    private static Order orderWithTotal(Long id, Product product, int quantity) {
        Order order = order(id);
        order.addItem(product, quantity);
        return order;
    }

    static Order order(Long id) {
        Order order = new Order();
        order.setId(id);
        order.setCustomerName("Ana");
        order.setCustomerEmail("ana@example.com");
        order.setShippingAddress("1 Main St");
        order.setCurrency("USD", 2);
        return order;
    }
}
