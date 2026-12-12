package com.blossom.commerce.service;

import com.blossom.commerce.dto.AddCartItemRequest;
import com.blossom.commerce.dto.CartResponse;
import com.blossom.commerce.dto.UpdateCartItemRequest;
import com.blossom.commerce.exception.BusinessException;
import com.blossom.commerce.exception.InsufficientStockException;
import com.blossom.commerce.exception.ResourceNotFoundException;
import com.blossom.commerce.model.Cart;
import com.blossom.commerce.model.CartItem;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.model.User;
import com.blossom.commerce.repository.CartRepository;
import com.blossom.commerce.repository.ProductRepository;
import com.blossom.commerce.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operates on the cart of a given user; the cart is created the first time it is needed.
 */
@Service
@Transactional
public class CartService {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public CartService(CartRepository cartRepository, ProductRepository productRepository,
                       UserRepository userRepository) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    public CartResponse getCart(Long userId) {
        return CartResponse.from(getOrCreateCart(userId));
    }

    /**
     * Adds a product to the cart; if it is already there, the quantities are added up.
     */
    public CartResponse addItem(Long userId, AddCartItemRequest request) {
        Cart cart = getOrCreateCart(userId);
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> ResourceNotFoundException.of("Product", request.productId()));

        cart.findItem(product.getId()).ifPresentOrElse(
                item -> {
                    int newQuantity = item.getQuantity() + request.quantity();
                    ensureStock(product, newQuantity);
                    item.setQuantity(newQuantity);
                    cart.touch();
                },
                () -> {
                    ensureStock(product, request.quantity());
                    cart.addItem(product, request.quantity());
                });
        return CartResponse.from(cartRepository.saveAndFlush(cart));
    }

    public CartResponse updateItem(Long userId, Long productId, UpdateCartItemRequest request) {
        Cart cart = getOrCreateCart(userId);
        CartItem item = getItem(cart, productId);
        ensureStock(item.getProduct(), request.quantity());
        item.setQuantity(request.quantity());
        cart.touch();
        return CartResponse.from(cartRepository.saveAndFlush(cart));
    }

    public CartResponse removeItem(Long userId, Long productId) {
        Cart cart = getOrCreateCart(userId);
        cart.removeItem(getItem(cart, productId));
        return CartResponse.from(cartRepository.saveAndFlush(cart));
    }

    public CartResponse clear(Long userId) {
        Cart cart = getOrCreateCart(userId);
        cart.clear();
        return CartResponse.from(cartRepository.saveAndFlush(cart));
    }

    private Cart getOrCreateCart(Long userId) {
        return cartRepository.findWithItemsByOwnerId(userId).orElseGet(() -> {
            User owner = userRepository.findById(userId)
                    .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "User no longer exists"));
            return cartRepository.save(new Cart(owner));
        });
    }

    private static CartItem getItem(Cart cart, Long productId) {
        return cart.findItem(productId).orElseThrow(() -> new ResourceNotFoundException(
                "Product " + productId + " is not in the cart"));
    }

    private static void ensureStock(Product product, int quantity) {
        if (!product.hasStock(quantity)) {
            throw new InsufficientStockException(product.getName(), quantity, product.getStock());
        }
    }
}
