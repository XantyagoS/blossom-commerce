package com.blossom.commerce.controller;

import com.blossom.commerce.dto.AddCartItemRequest;
import com.blossom.commerce.dto.CartResponse;
import com.blossom.commerce.dto.UpdateCartItemRequest;
import com.blossom.commerce.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Cart", description = "Anonymous shopping carts identified by UUID. "
        + "Every operation returns the updated cart. Stock is validated here but only decremented at checkout.")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @PostMapping
    @Operation(summary = "Create an empty cart")
    @ApiResponse(responseCode = "201", description = "Created; keep the returned id to operate on the cart")
    public ResponseEntity<CartResponse> create() {
        CartResponse cart = cartService.create();
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(cart.id()).toUri();
        return ResponseEntity.created(location).body(cart);
    }

    @GetMapping("/{cartId}")
    @Operation(summary = "Get a cart")
    @ApiResponse(responseCode = "200", description = "The cart with current prices and subtotal")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.NotFound
    public CartResponse get(@PathVariable UUID cartId) {
        return cartService.findById(cartId);
    }

    @PostMapping("/{cartId}/items")
    @Operation(summary = "Add a product to the cart",
            description = "If the product is already in the cart, the quantities are added up.")
    @ApiResponse(responseCode = "200", description = "The updated cart")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.NotFound
    @ApiErrorResponses.Conflict
    public CartResponse addItem(@PathVariable UUID cartId, @Valid @RequestBody AddCartItemRequest request) {
        return cartService.addItem(cartId, request);
    }

    @PutMapping("/{cartId}/items/{productId}")
    @Operation(summary = "Change the quantity of a cart item")
    @ApiResponse(responseCode = "200", description = "The updated cart")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.NotFound
    @ApiErrorResponses.Conflict
    public CartResponse updateItem(@PathVariable UUID cartId, @PathVariable Long productId,
                                   @Valid @RequestBody UpdateCartItemRequest request) {
        return cartService.updateItem(cartId, productId, request);
    }

    @DeleteMapping("/{cartId}/items/{productId}")
    @Operation(summary = "Remove an item from the cart")
    @ApiResponse(responseCode = "200", description = "The updated cart")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.NotFound
    public CartResponse removeItem(@PathVariable UUID cartId, @PathVariable Long productId) {
        return cartService.removeItem(cartId, productId);
    }

    @DeleteMapping("/{cartId}/items")
    @Operation(summary = "Empty the cart")
    @ApiResponse(responseCode = "200", description = "The empty cart")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.NotFound
    public CartResponse clear(@PathVariable UUID cartId) {
        return cartService.clear(cartId);
    }
}
