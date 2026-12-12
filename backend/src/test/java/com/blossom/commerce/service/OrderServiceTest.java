package com.blossom.commerce.service;

import static com.blossom.commerce.service.CartServiceTest.product;
import static com.blossom.commerce.service.CartServiceTest.user;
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
import com.blossom.commerce.model.Role;
import com.blossom.commerce.model.User;
import com.blossom.commerce.repository.CartRepository;
import com.blossom.commerce.repository.OrderRepository;
import com.blossom.commerce.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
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

    private static final Instant NOW = Instant.parse("2026-12-12T10:00:00Z");
    private static final AuthenticatedUser ANA = new AuthenticatedUser(1L, "ana@example.com", Role.CUSTOMER);
    private static final AuthenticatedUser LUIS = new AuthenticatedUser(2L, "luis@example.com", Role.CUSTOMER);
    private static final AuthenticatedUser ADMIN = new AuthenticatedUser(99L, "admin@shop.test", Role.ADMIN);

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CartRepository cartRepository;

    private OrderService orderService;

    private User ana;
    private Cart cart;
    private Product diver;
    private Product chrono;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, cartRepository, Clock.fixed(NOW, ZoneOffset.UTC));
        ana = user(ANA.id(), ANA.email());
        cart = new Cart(ana);
        diver = product(1L, "Diver", 1_000L, 5);
        chrono = product(2L, "Chronograph", 750L, 3);
    }

    @Test
    void checkoutCreatesOrderForCartOwnerDecrementsStockAndClearsCart() {
        cart.addItem(diver, 2);
        cart.addItem(chrono, 3);
        when(cartRepository.findWithItemsByOwnerId(ANA.id())).thenReturn(Optional.of(cart));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order order = inv.getArgument(0);
            order.setId(10L);
            return order;
        });

        OrderResponse response = orderService.checkout(ANA.id(), new CheckoutRequest(" 1 Main St "));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(response.customerId()).isEqualTo(ANA.id());
        assertThat(response.customerName()).isEqualTo("Ana");
        assertThat(response.customerEmail()).isEqualTo("ana@example.com");
        assertThat(response.shippingAddress()).isEqualTo("1 Main St");
        assertThat(response.totalItems()).isEqualTo(5);
        assertThat(response.total()).isEqualTo(new Money(4_250L, "USD", 2));
        assertThat(diver.getStock()).isEqualTo(3);
        assertThat(chrono.getStock()).isZero();
        assertThat(cart.isEmpty()).isTrue();
    }

    @Test
    void checkoutFailsWhenUserHasNoCart() {
        when(cartRepository.findWithItemsByOwnerId(ANA.id())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.checkout(ANA.id(), new CheckoutRequest("1 Main St")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus())
                        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
    }

    @Test
    void checkoutFailsWhenCartEmpty() {
        when(cartRepository.findWithItemsByOwnerId(ANA.id())).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> orderService.checkout(ANA.id(), new CheckoutRequest("1 Main St")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Cart is empty");
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkoutFailsWithoutTouchingStockWhenAnyItemLacksStock() {
        cart.addItem(diver, 2);
        cart.addItem(chrono, 3);
        chrono.setStock(1);
        when(cartRepository.findWithItemsByOwnerId(ANA.id())).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> orderService.checkout(ANA.id(), new CheckoutRequest("1 Main St")))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Chronograph");
        assertThat(diver.getStock()).isEqualTo(5);
        assertThat(chrono.getStock()).isEqualTo(1);
        assertThat(cart.getItems()).hasSize(2);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void payMovesOwnCreatedOrderToPaid() {
        Order order = orderOf(ana, 1L, diver, 2);
        when(orderRepository.findWithItemsById(1L)).thenReturn(Optional.of(order));
        when(orderRepository.saveAndFlush(order)).thenReturn(order);

        OrderResponse response = orderService.pay(ANA, 1L, new PaymentRequest(PaymentMethod.CREDIT_CARD, 2_000L));

        assertThat(response.status()).isEqualTo(OrderStatus.PAID);
        assertThat(response.payment().method()).isEqualTo(PaymentMethod.CREDIT_CARD);
        assertThat(response.payment().reference()).matches("PAY-[0-9A-F]{16}");
        assertThat(response.payment().paidAt()).isEqualTo(NOW);
    }

    @Test
    void payOtherUsersOrderLooksNotFound() {
        Order order = orderOf(ana, 1L, diver, 2);
        when(orderRepository.findWithItemsById(1L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.pay(LUIS, 1L, new PaymentRequest(PaymentMethod.CREDIT_CARD, 2_000L)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
    }

    @Test
    void payFailsWhenAmountDoesNotMatchTotal() {
        Order order = orderOf(ana, 1L, diver, 2);
        when(orderRepository.findWithItemsById(1L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.pay(ANA, 1L, new PaymentRequest(PaymentMethod.CREDIT_CARD, 1_999L)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("does not match order total 2000")
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus())
                        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void payFailsWhenOrderAlreadyPaid() {
        Order order = orderOf(ana, 1L, diver, 1);
        order.markPaid(PaymentMethod.BANK_TRANSFER, "PAY-1", NOW);
        when(orderRepository.findWithItemsById(1L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.pay(ANA, 1L, new PaymentRequest(PaymentMethod.CREDIT_CARD, 1_000L)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("is PAID")
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void payFailsWhenOrderMissing() {
        when(orderRepository.findWithItemsById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.pay(ANA, 1L, new PaymentRequest(PaymentMethod.CREDIT_CARD, 1L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findByIdAllowsOwnerAndAdminButHidesFromOthers() {
        Order order = orderOf(ana, 1L, diver, 1);
        when(orderRepository.findWithItemsById(1L)).thenReturn(Optional.of(order));

        assertThat(orderService.findById(ANA, 1L).id()).isEqualTo(1L);
        assertThat(orderService.findById(ADMIN, 1L).id()).isEqualTo(1L);
        assertThatThrownBy(() -> orderService.findById(LUIS, 1L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Order");
    }

    @Test
    void findAllForCustomerOnlyReturnsOwnOrdersAndIgnoresEmailFilter() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(orderRepository.findByCustomerId(ANA.id(), pageable))
                .thenReturn(new PageImpl<>(List.of(orderOf(ana, 1L, diver, 1)), pageable, 1));

        PageResponse<OrderResponse> page = orderService.findAll(ANA, "luis@example.com", pageable);

        assertThat(page.content()).extracting(OrderResponse::id).containsExactly(1L);
        verify(orderRepository, never()).findByCustomerEmailIgnoreCase(any(), any());
        verify(orderRepository, never()).findAll(any(PageRequest.class));
    }

    @Test
    void findAllForAdminCanFilterByEmail() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(orderRepository.findByCustomerEmailIgnoreCase("ana@example.com", pageable))
                .thenReturn(new PageImpl<>(List.of(orderOf(ana, 1L, diver, 1)), pageable, 1));

        PageResponse<OrderResponse> page = orderService.findAll(ADMIN, " ana@example.com ", pageable);

        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    void findAllForAdminWithoutFilterListsEverything() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(orderRepository.findAll(pageable)).thenReturn(new PageImpl<>(
                List.of(orderOf(ana, 1L, diver, 1), orderOf(user(2L, "luis@example.com"), 2L, diver, 1)), pageable, 2));

        assertThat(orderService.findAll(ADMIN, null, pageable).totalElements()).isEqualTo(2);
    }

    private static Order orderOf(User customer, Long id, Product product, int quantity) {
        Order order = new Order();
        order.setId(id);
        order.setCustomer(customer);
        order.setShippingAddress("1 Main St");
        order.setCurrency("USD", 2);
        order.addItem(product, quantity);
        return order;
    }
}
