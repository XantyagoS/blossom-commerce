package com.blossom.commerce.service;

import com.blossom.commerce.dto.CheckoutRequest;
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
import com.blossom.commerce.model.Product;
import com.blossom.commerce.model.StoreCurrency;
import com.blossom.commerce.model.User;
import com.blossom.commerce.repository.CartRepository;
import com.blossom.commerce.repository.OrderRepository;
import com.blossom.commerce.repository.ProductRepository;
import com.blossom.commerce.repository.UserRepository;
import com.blossom.commerce.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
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
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public OrderService(OrderRepository orderRepository, CartRepository cartRepository,
                        ProductRepository productRepository, UserRepository userRepository, Clock clock) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    /**
     * Places an order with one or more products: from the user's cart (then emptied), or from the
     * {@code items} of the request (the cart is left untouched). Validates and decrements stock and
     * snapshots current names and prices. All or nothing.
     */
    @Transactional
    public OrderResponse checkout(Long userId, CheckoutRequest request) {
        return request.fromCart() ? checkoutCart(userId, request) : checkoutItems(userId, request);
    }

    private OrderResponse checkoutCart(Long userId, CheckoutRequest request) {
        Cart cart = cartRepository.findWithItemsByOwnerId(userId)
                .orElseThrow(() -> new BusinessException(EMPTY_CART));
        if (cart.isEmpty()) {
            throw new BusinessException(EMPTY_CART);
        }
        List<Line> lines = cart.getItems().stream()
                .map(item -> new Line(item.getProduct(), item.getQuantity()))
                .toList();
        OrderResponse order = placeOrder(cart.getOwner(), request.shippingAddress(), lines);
        cart.clear();
        return order;
    }

    private OrderResponse checkoutItems(Long userId, CheckoutRequest request) {
        User customer = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "User no longer exists"));

        // Merge repeated products, keeping the order in which they were first listed.
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (OrderItemRequest item : request.items()) {
            quantities.merge(item.productId(), item.quantity(), Math::addExact);
        }
        Map<Long, Product> products = productRepository.findAllById(quantities.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        List<Line> lines = quantities.entrySet().stream()
                .map(entry -> {
                    Product product = products.get(entry.getKey());
                    if (product == null) {
                        throw ResourceNotFoundException.of("Product", entry.getKey());
                    }
                    return new Line(product, entry.getValue());
                })
                .toList();
        return placeOrder(customer, request.shippingAddress(), lines);
    }

    private OrderResponse placeOrder(User customer, String shippingAddress, List<Line> lines) {
        Order order = new Order();
        order.setCustomer(customer);
        order.setShippingAddress(shippingAddress.trim());
        order.setCurrency(StoreCurrency.CODE, StoreCurrency.DECIMALS);

        // Validate every line first so stock is never partially decremented.
        for (Line line : lines) {
            if (!line.product().hasStock(line.quantity())) {
                throw new InsufficientStockException(line.product().getName(), line.quantity(),
                        line.product().getStock());
            }
        }
        for (Line line : lines) {
            line.product().decreaseStock(line.quantity());
            order.addItem(line.product(), line.quantity());
        }
        return OrderResponse.from(orderRepository.save(order));
    }

    /** A product and the quantity ordered of it. */
    private record Line(Product product, int quantity) {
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
