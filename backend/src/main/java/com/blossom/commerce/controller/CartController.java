package com.blossom.commerce.controller;

import com.blossom.commerce.dto.AddCartItemRequest;
import com.blossom.commerce.dto.CartResponse;
import com.blossom.commerce.dto.UpdateCartItemRequest;
import com.blossom.commerce.security.AuthenticatedUser;
import com.blossom.commerce.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@SecurityRequirement(name = OpenApiSecurity.BEARER)
@Tag(name = "Cart", description = "Cart of the authenticated user, created on first use. "
        + "Every operation returns the updated cart. Stock is validated here but only decremented at checkout.")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    @Operation(summary = "Get my cart")
    @ApiResponse(responseCode = "200", description = "The cart with current prices and subtotal")
    @ApiErrorResponses.Unauthorized
    public CartResponse get(@AuthenticationPrincipal Jwt jwt) {
        return cartService.getCart(userId(jwt));
    }

    @PostMapping("/items")
    @Operation(summary = "Add a product to my cart",
            description = "If the product is already in the cart, the quantities are added up.")
    @ApiResponse(responseCode = "200", description = "The updated cart")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.Unauthorized
    @ApiErrorResponses.NotFound
    @ApiErrorResponses.Conflict
    public CartResponse addItem(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddCartItemRequest request) {
        return cartService.addItem(userId(jwt), request);
    }

    @PutMapping("/items/{productId}")
    @Operation(summary = "Change the quantity of an item in my cart")
    @ApiResponse(responseCode = "200", description = "The updated cart")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.Unauthorized
    @ApiErrorResponses.NotFound
    @ApiErrorResponses.Conflict
    public CartResponse updateItem(@AuthenticationPrincipal Jwt jwt, @PathVariable Long productId,
                                   @Valid @RequestBody UpdateCartItemRequest request) {
        return cartService.updateItem(userId(jwt), productId, request);
    }

    @DeleteMapping("/items/{productId}")
    @Operation(summary = "Remove an item from my cart")
    @ApiResponse(responseCode = "200", description = "The updated cart")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.Unauthorized
    @ApiErrorResponses.NotFound
    public CartResponse removeItem(@AuthenticationPrincipal Jwt jwt, @PathVariable Long productId) {
        return cartService.removeItem(userId(jwt), productId);
    }

    @DeleteMapping("/items")
    @Operation(summary = "Empty my cart")
    @ApiResponse(responseCode = "200", description = "The empty cart")
    @ApiErrorResponses.Unauthorized
    public CartResponse clear(@AuthenticationPrincipal Jwt jwt) {
        return cartService.clear(userId(jwt));
    }

    private static Long userId(Jwt jwt) {
        return AuthenticatedUser.from(jwt).id();
    }
}
