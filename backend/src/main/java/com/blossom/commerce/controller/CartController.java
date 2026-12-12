package com.blossom.commerce.controller;

import com.blossom.commerce.dto.AddCartItemRequest;
import com.blossom.commerce.dto.CartResponse;
import com.blossom.commerce.dto.UpdateCartItemRequest;
import com.blossom.commerce.service.CartService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/carts")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @PostMapping
    public ResponseEntity<CartResponse> create() {
        CartResponse cart = cartService.create();
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(cart.id()).toUri();
        return ResponseEntity.created(location).body(cart);
    }

    @GetMapping("/{cartId}")
    public CartResponse get(@PathVariable UUID cartId) {
        return cartService.findById(cartId);
    }

    @PostMapping("/{cartId}/items")
    public CartResponse addItem(@PathVariable UUID cartId, @Valid @RequestBody AddCartItemRequest request) {
        return cartService.addItem(cartId, request);
    }

    @PutMapping("/{cartId}/items/{productId}")
    public CartResponse updateItem(@PathVariable UUID cartId, @PathVariable Long productId,
                                   @Valid @RequestBody UpdateCartItemRequest request) {
        return cartService.updateItem(cartId, productId, request);
    }

    @DeleteMapping("/{cartId}/items/{productId}")
    public CartResponse removeItem(@PathVariable UUID cartId, @PathVariable Long productId) {
        return cartService.removeItem(cartId, productId);
    }

    @DeleteMapping("/{cartId}/items")
    public CartResponse clear(@PathVariable UUID cartId) {
        return cartService.clear(cartId);
    }
}
