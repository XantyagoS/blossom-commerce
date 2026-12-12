package com.blossom.commerce.service;

import com.blossom.commerce.config.CurrencyProperties;
import com.blossom.commerce.dto.AddCartItemRequest;
import com.blossom.commerce.dto.CartResponse;
import com.blossom.commerce.dto.UpdateCartItemRequest;
import com.blossom.commerce.exception.InsufficientStockException;
import com.blossom.commerce.exception.ResourceNotFoundException;
import com.blossom.commerce.model.Cart;
import com.blossom.commerce.model.CartItem;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.CartRepository;
import com.blossom.commerce.repository.ProductRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CartService {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final CurrencyProperties currency;

    public CartService(CartRepository cartRepository, ProductRepository productRepository,
                       CurrencyProperties currency) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.currency = currency;
    }

    @Transactional
    public CartResponse create() {
        return toResponse(cartRepository.save(new Cart()));
    }

    public CartResponse findById(UUID cartId) {
        return toResponse(getCart(cartId));
    }

    /**
     * Adds a product to the cart; if it is already there, the quantities are added up.
     */
    @Transactional
    public CartResponse addItem(UUID cartId, AddCartItemRequest request) {
        Cart cart = getCart(cartId);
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
        return toResponse(cartRepository.saveAndFlush(cart));
    }

    @Transactional
    public CartResponse updateItem(UUID cartId, Long productId, UpdateCartItemRequest request) {
        Cart cart = getCart(cartId);
        CartItem item = getItem(cart, productId);
        ensureStock(item.getProduct(), request.quantity());
        item.setQuantity(request.quantity());
        cart.touch();
        return toResponse(cartRepository.saveAndFlush(cart));
    }

    @Transactional
    public CartResponse removeItem(UUID cartId, Long productId) {
        Cart cart = getCart(cartId);
        cart.removeItem(getItem(cart, productId));
        return toResponse(cartRepository.saveAndFlush(cart));
    }

    @Transactional
    public CartResponse clear(UUID cartId) {
        Cart cart = getCart(cartId);
        cart.clear();
        return toResponse(cartRepository.saveAndFlush(cart));
    }

    private CartResponse toResponse(Cart cart) {
        return CartResponse.from(cart, currency);
    }

    Cart getCart(UUID cartId) {
        return cartRepository.findWithItemsById(cartId)
                .orElseThrow(() -> ResourceNotFoundException.of("Cart", cartId));
    }

    private static CartItem getItem(Cart cart, Long productId) {
        return cart.findItem(productId).orElseThrow(() -> new ResourceNotFoundException(
                "Product " + productId + " is not in cart " + cart.getId()));
    }

    private static void ensureStock(Product product, int quantity) {
        if (!product.hasStock(quantity)) {
            throw new InsufficientStockException(product.getName(), quantity, product.getStock());
        }
    }
}
