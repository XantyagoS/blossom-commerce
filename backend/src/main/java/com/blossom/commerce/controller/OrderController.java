package com.blossom.commerce.controller;

import com.blossom.commerce.dto.CheckoutRequest;
import com.blossom.commerce.dto.OrderResponse;
import com.blossom.commerce.dto.PageResponse;
import com.blossom.commerce.dto.PaymentRequest;
import com.blossom.commerce.exception.ApiError;
import com.blossom.commerce.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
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
@Tag(name = "Orders", description = "Checkout, payment and order queries. Lifecycle: CREATED -> PAID.")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(summary = "Checkout: create an order from a cart",
            description = "In one transaction: validates stock for every item, decrements it, snapshots names and "
                    + "prices into the order and empties the cart. The order starts as CREATED.")
    @ApiResponse(responseCode = "201", description = "Order created; the Location header points to it")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.NotFound
    @ApiErrorResponses.Conflict
    @ApiErrorResponses.Unprocessable
    public ResponseEntity<OrderResponse> checkout(@Valid @RequestBody CheckoutRequest request) {
        OrderResponse order = orderService.checkout(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(order.id()).toUri();
        return ResponseEntity.created(location).body(order);
    }

    @GetMapping
    @Operation(summary = "List orders", description = "Newest first by default.")
    @ApiResponse(responseCode = "200", description = "Page of orders")
    @ApiErrorResponses.BadRequest
    public PageResponse<OrderResponse> list(
            @Parameter(description = "Filter by customer email, case-insensitive", example = "ana@example.com")
            @RequestParam(required = false) String email,
            @ParameterObject
            @PageableDefault(size = 20, sort = {"createdAt", "id"}, direction = Sort.Direction.DESC) Pageable pageable) {
        return orderService.findAll(email, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an order")
    @ApiResponse(responseCode = "200", description = "The order")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.NotFound
    public OrderResponse get(@PathVariable Long id) {
        return orderService.findById(id);
    }

    @PostMapping("/{id}/payment")
    @Operation(summary = "Pay an order (CREATED -> PAID)",
            description = "Simulated payment: no gateway is called and no card data is collected. "
                    + "`amount` (minor units) must match the order total exactly.")
    @ApiResponse(responseCode = "200", description = "The paid order, including payment method, reference and date")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.NotFound
    @ApiResponse(responseCode = "409", description = "The order is not in CREATED status (e.g. already paid)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "422", description = "The amount does not match the order total",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public OrderResponse pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest request) {
        return orderService.pay(id, request);
    }
}
