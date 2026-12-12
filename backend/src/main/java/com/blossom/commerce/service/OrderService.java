package com.blossom.commerce.service;

import com.blossom.commerce.dto.CheckoutRequest;
import com.blossom.commerce.dto.OrderResponse;
import com.blossom.commerce.dto.PageResponse;
import com.blossom.commerce.exception.BusinessException;
import com.blossom.commerce.exception.InsufficientStockException;
import com.blossom.commerce.exception.ResourceNotFoundException;
import com.blossom.commerce.model.Cart;
import com.blossom.commerce.model.CartItem;
import com.blossom.commerce.model.Order;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.CartRepository;
import com.blossom.commerce.repository.OrderRepository;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;

    public OrderService(OrderRepository orderRepository, CartRepository cartRepository) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
    }

    /**
     * Crea un pedido con el contenido del carrito: valida stock, lo descuenta,
     * copia precios y nombres actuales y deja el carrito vacío. Todo o nada.
     */
    @Transactional
    public OrderResponse checkout(CheckoutRequest request) {
        Cart cart = cartRepository.findWithItemsById(request.cartId())
                .orElseThrow(() -> ResourceNotFoundException.of("Carrito", request.cartId()));
        if (cart.isEmpty()) {
            throw new BusinessException("El carrito está vacío; agrega productos antes de crear el pedido");
        }

        Order order = new Order();
        order.setCustomerName(request.customerName().trim());
        order.setCustomerEmail(request.customerEmail().trim().toLowerCase(Locale.ROOT));
        order.setShippingAddress(request.shippingAddress().trim());

        // Primero se valida todo el carrito para no descontar stock parcialmente.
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

    public PageResponse<OrderResponse> findAll(String customerEmail, Pageable pageable) {
        Page<Order> page = StringUtils.hasText(customerEmail)
                ? orderRepository.findByCustomerEmailIgnoreCase(customerEmail.trim(), pageable)
                : orderRepository.findAll(pageable);
        return PageResponse.from(page, OrderResponse::from);
    }

    public OrderResponse findById(Long id) {
        return orderRepository.findWithItemsById(id)
                .map(OrderResponse::from)
                .orElseThrow(() -> ResourceNotFoundException.of("Pedido", id));
    }
}
