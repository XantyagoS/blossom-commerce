package com.blossom.commerce.service;

import com.blossom.commerce.dto.CheckoutRequest;
import com.blossom.commerce.dto.OrderResponse;
import com.blossom.commerce.dto.PageResponse;
import com.blossom.commerce.dto.PaymentRequest;
import com.blossom.commerce.exception.BusinessException;
import com.blossom.commerce.exception.InsufficientStockException;
import com.blossom.commerce.exception.ResourceNotFoundException;
import com.blossom.commerce.model.Cart;
import com.blossom.commerce.model.CartItem;
import com.blossom.commerce.model.Order;
import com.blossom.commerce.model.OrderStatus;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.model.StoreCurrency;
import com.blossom.commerce.repository.CartRepository;
import com.blossom.commerce.repository.OrderRepository;
import com.blossom.commerce.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Checkout, payment and queries. Customers only see and pay their own orders (others answer 404,
 * so their existence is not revealed); admins can see every order.
 */
@Service
@Transactional(readOnly = true)
public class OrderService {

    private static final String EMPTY_CART = "Cart is empty; add products before placing an order";

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final Clock clock;

    public OrderService(OrderRepository orderRepository, CartRepository cartRepository, Clock clock) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.clock = clock;
    }

    /**
     * Creates an order from the user's cart: validates and decrements stock,
     * snapshots current names and prices, and empties the cart. All or nothing.
     */
    @Transactional
    public OrderResponse checkout(Long userId, CheckoutRequest request) {
        Cart cart = cartRepository.findWithItemsByOwnerId(userId)
                .orElseThrow(() -> new BusinessException(EMPTY_CART));
        if (cart.isEmpty()) {
            throw new BusinessException(EMPTY_CART);
        }

        Order order = new Order();
        order.setCustomer(cart.getOwner());
        order.setShippingAddress(request.shippingAddress().trim());
        order.setCurrency(StoreCurrency.CODE, StoreCurrency.DECIMALS);

        // Validate the whole cart first so stock is never partially decremented.
        for (CartItem item : cart.getItems()) {
            Product product = item.getProduct();
            if (!product.hasStock(item.getQuantity())) {
                throw new InsufficientStockException(product.getName(), item.getQuantity(), product.getStock());
            }
        }
        for (CartItem item : cart.getItems()) {
            item.getProduct().decreaseStock(item.getQuantity());
            order.addItem(item.getProduct(), item.getQuantity());
        }

        Order saved = orderRepository.save(order);
        cart.clear();
        return OrderResponse.from(saved);
    }

    /**
     * Registers a (simulated) payment for one of the caller's CREATED orders and moves it to PAID.
     * The amount must match the order total exactly.
     */
    @Transactional
    public OrderResponse pay(AuthenticatedUser caller, Long orderId, PaymentRequest request) {
        Order order = getOrder(orderId);
        if (!order.isOwnedBy(caller.id())) {
            throw ResourceNotFoundException.of("Order", orderId);
        }
        if (order.getStatus() != OrderStatus.CREATED) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Order " + orderId + " cannot be paid because it is " + order.getStatus());
        }
        if (request.amount() != order.getTotal()) {
            throw new BusinessException("Payment amount " + request.amount()
                    + " does not match order total " + order.getTotal());
        }
        String reference = "PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);
        order.markPaid(request.method(), reference, Instant.now(clock).truncatedTo(ChronoUnit.MICROS));
        return OrderResponse.from(orderRepository.saveAndFlush(order));
    }

    /**
     * Customers get their own orders; admins get every order, optionally filtered by customer email.
     */
    public PageResponse<OrderResponse> findAll(AuthenticatedUser caller, String customerEmail, Pageable pageable) {
        Page<Order> page;
        if (!caller.isAdmin()) {
            page = orderRepository.findByCustomerId(caller.id(), pageable);
        } else if (StringUtils.hasText(customerEmail)) {
            page = orderRepository.findByCustomerEmailIgnoreCase(customerEmail.trim(), pageable);
        } else {
            page = orderRepository.findAll(pageable);
        }
        return PageResponse.from(page, OrderResponse::from);
    }

    public OrderResponse findById(AuthenticatedUser caller, Long id) {
        Order order = getOrder(id);
        if (!caller.isAdmin() && !order.isOwnedBy(caller.id())) {
            throw ResourceNotFoundException.of("Order", id);
        }
        return OrderResponse.from(order);
    }

    private Order getOrder(Long id) {
        return orderRepository.findWithItemsById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Order", id));
    }
}
