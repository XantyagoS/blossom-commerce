package com.blossom.commerce.controller;

import com.blossom.commerce.dto.CheckoutRequest;
import com.blossom.commerce.dto.OrderResponse;
import com.blossom.commerce.dto.PageResponse;
import com.blossom.commerce.dto.PaymentRequest;
import com.blossom.commerce.exception.ApiError;
import com.blossom.commerce.security.AuthenticatedUser;
import com.blossom.commerce.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/orders")
@SecurityRequirement(name = OpenApiSecurity.BEARER)
@Tag(name = "Orders", description = "Checkout, payment and order queries. Lifecycle: CREATED -> PAID. "
        + "Customers only see their own orders; admins see every order.")
public class OrderController {

    private static final SortWhitelist SORTABLE = SortWhitelist.of("id", "createdAt", "status", "total", "paidAt");

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(summary = "Place an order with one or more products",
            description = "Without `items`, orders the caller's cart and empties it. With `items` (productId and "
                    + "quantity, repeated products merged), orders those products and leaves the cart untouched. "
                    + "In one transaction: validates stock for every line, decrements it and snapshots names and "
                    + "prices into the order. Customer name and email come from the account. "
                    + "The order starts as CREATED.")
    @ApiResponse(responseCode = "201", description = "Order created; the Location header points to it")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.Unauthorized
    @ApiErrorResponses.Conflict
    @ApiErrorResponses.Unprocessable
    public ResponseEntity<OrderResponse> checkout(@AuthenticationPrincipal Jwt jwt,
                                                  @Valid @RequestBody CheckoutRequest request) {
        OrderResponse order = orderService.checkout(AuthenticatedUser.from(jwt).id(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(order.id()).toUri();
        return ResponseEntity.created(location).body(order);
    }

    @GetMapping
    @Operation(summary = "List orders", description = "Customers get their own orders; admins get all. Newest first. "
            + "`sort` accepts id, createdAt, status, total and paidAt.")
    @ApiResponse(responseCode = "200", description = "Page of orders")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.Unauthorized
    public PageResponse<OrderResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Admins only: filter by customer email, case-insensitive",
                    example = "ana@example.com")
            @RequestParam(required = false) String email,
            @ParameterObject
            @PageableDefault(size = 20, sort = {"createdAt", "id"}, direction = Sort.Direction.DESC) Pageable pageable) {
        return orderService.findAll(AuthenticatedUser.from(jwt), email, SORTABLE.check(pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an order")
    @ApiResponse(responseCode = "200", description = "The order")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.Unauthorized
    @ApiErrorResponses.NotFound
    public OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return orderService.findById(AuthenticatedUser.from(jwt), id);
    }

    @PostMapping("/{id}/payment")
    @Operation(summary = "Pay one of my orders (CREATED -> PAID)",
            description = "Simulated payment: no gateway is called and no card data is collected. "
                    + "`amount` (minor units) must match the order total exactly.")
    @ApiResponse(responseCode = "200", description = "The paid order, including payment method, reference and date")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.Unauthorized
    @ApiErrorResponses.NotFound
    @ApiResponse(responseCode = "409", description = "The order is not in CREATED status (e.g. already paid)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "422", description = "The amount does not match the order total",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public OrderResponse pay(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                             @Valid @RequestBody PaymentRequest request) {
        return orderService.pay(AuthenticatedUser.from(jwt), id, request);
    }
}
