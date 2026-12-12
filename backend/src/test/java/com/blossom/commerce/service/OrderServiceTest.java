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
import com.blossom.commerce.dto.OrderItemRequest;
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
import com.blossom.commerce.repository.ProductRepository;
import com.blossom.commerce.repository.UserRepository;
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

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    private OrderService orderService;

    private User ana;
    private Cart cart;
    private Product roses;
    private Product tulips;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, cartRepository, productRepository, userRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
        ana = user(ANA.id(), ANA.email());
        cart = new Cart(ana);
        roses = product(1L, "Roses", 1_000L, 5);
        tulips = product(2L, "Tulips", 750L, 3);
    }

    @Test
    void checkoutCreatesOrderForCartOwnerDecrementsStockAndClearsCart() {
        cart.addItem(roses, 2);
        cart.addItem(tulips, 3);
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
        assertThat(roses.getStock()).isEqualTo(3);
        assertThat(tulips.getStock()).isZero();
        assertThat(cart.isEmpty()).isTrue();
    }

    @Test
    void checkoutWithItemsOrdersThoseProductsMergesRepeatsAndLeavesCartAlone() {
        cart.addItem(roses, 1);
        when(userRepository.findById(ANA.id())).thenReturn(Optional.of(ana));
        when(productRepository.findAllById(any())).thenReturn(List.of(roses, tulips));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = orderService.checkout(ANA.id(), new CheckoutRequest("1 Main St", List.of(
                new OrderItemRequest(2L, 1), new OrderItemRequest(1L, 2), new OrderItemRequest(2L, 1))));

        assertThat(response.items()).extracting(i -> i.productName()).containsExactly("Tulips", "Roses");
        assertThat(response.items()).extracting(i -> i.quantity()).containsExactly(2, 2);
        assertThat(response.total()).isEqualTo(new Money(3_500L, "USD", 2));
        assertThat(roses.getStock()).isEqualTo(3);
        assertThat(tulips.getStock()).isEqualTo(1);
        assertThat(cart.getTotalItems()).isEqualTo(1);
        verify(cartRepository, never()).findWithItemsByOwnerId(any());
    }

    @Test
    void checkoutWithUnknownProductFailsWithNotFound() {
        when(userRepository.findById(ANA.id())).thenReturn(Optional.of(ana));
        when(productRepository.findAllById(any())).thenReturn(List.of(roses));

        assertThatThrownBy(() -> orderService.checkout(ANA.id(), new CheckoutRequest("1 Main St", List.of(
                new OrderItemRequest(1L, 1), new OrderItemRequest(42L, 1)))))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Product with id 42 not found");
        assertThat(roses.getStock()).isEqualTo(5);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkoutWithItemsFailsWithoutTouchingStockWhenAnyLacksStock() {
        when(userRepository.findById(ANA.id())).thenReturn(Optional.of(ana));
        when(productRepository.findAllById(any())).thenReturn(List.of(roses, tulips));

        assertThatThrownBy(() -> orderService.checkout(ANA.id(), new CheckoutRequest("1 Main St", List.of(
                new OrderItemRequest(1L, 2), new OrderItemRequest(2L, 4)))))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Tulips");
        assertThat(roses.getStock()).isEqualTo(5);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkoutWithItemsFailsWhenUserNoLongerExists() {
        when(userRepository.findById(ANA.id())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.checkout(ANA.id(),
                new CheckoutRequest("1 Main St", List.of(new OrderItemRequest(1L, 1)))))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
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
        cart.addItem(roses, 2);
        cart.addItem(tulips, 3);
        tulips.setStock(1);
        when(cartRepository.findWithItemsByOwnerId(ANA.id())).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> orderService.checkout(ANA.id(), new CheckoutRequest("1 Main St")))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Tulips");
        assertThat(roses.getStock()).isEqualTo(5);
        assertThat(tulips.getStock()).isEqualTo(1);
        assertThat(cart.getItems()).hasSize(2);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void payMovesOwnCreatedOrderToPaid() {
        Order order = orderOf(ana, 1L, roses, 2);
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
        Order order = orderOf(ana, 1L, roses, 2);
        when(orderRepository.findWithItemsById(1L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.pay(LUIS, 1L, new PaymentRequest(PaymentMethod.CREDIT_CARD, 2_000L)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
    }

    @Test
    void payFailsWhenAmountDoesNotMatchTotal() {
        Order order = orderOf(ana, 1L, roses, 2);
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
        Order order = orderOf(ana, 1L, roses, 1);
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
        Order order = orderOf(ana, 1L, roses, 1);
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
                .thenReturn(new PageImpl<>(List.of(orderOf(ana, 1L, roses, 1)), pageable, 1));

        PageResponse<OrderResponse> page = orderService.findAll(ANA, "luis@example.com", pageable);

        assertThat(page.content()).extracting(OrderResponse::id).containsExactly(1L);
        verify(orderRepository, never()).findByCustomerEmailIgnoreCase(any(), any());
        verify(orderRepository, never()).findAll(any(PageRequest.class));
    }

    @Test
    void findAllForAdminCanFilterByEmail() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(orderRepository.findByCustomerEmailIgnoreCase("ana@example.com", pageable))
                .thenReturn(new PageImpl<>(List.of(orderOf(ana, 1L, roses, 1)), pageable, 1));

        PageResponse<OrderResponse> page = orderService.findAll(ADMIN, " ana@example.com ", pageable);

        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    void findAllForAdminWithoutFilterListsEverything() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(orderRepository.findAll(pageable)).thenReturn(new PageImpl<>(
                List.of(orderOf(ana, 1L, roses, 1), orderOf(user(2L, "luis@example.com"), 2L, roses, 1)), pageable, 2));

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
