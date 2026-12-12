package com.blossom.commerce.controller;

import com.blossom.commerce.dto.PageResponse;
import com.blossom.commerce.dto.ProductRequest;
import com.blossom.commerce.dto.ProductResponse;
import com.blossom.commerce.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/products")
@Tag(name = "Products", description = "Flower catalog. Reading is public; changes require the ADMIN role.")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "List products",
            description = "Paginated list. Supports `sort` by any product field, e.g. `price,desc` (default `id,asc`). "
                    + "Max page size is 100.")
    @ApiResponse(responseCode = "200", description = "Page of products")
    @ApiErrorResponses.BadRequest
    public PageResponse<ProductResponse> list(
            @Parameter(description = "Case-insensitive partial match on the name", example = "rose")
            @RequestParam(required = false) String q,
            @Parameter(description = "Exact category, case-insensitive", example = "bouquets")
            @RequestParam(required = false) String category,
            @ParameterObject
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return productService.findAll(q, category, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a product")
    @ApiResponse(responseCode = "200", description = "The product")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.NotFound
    public ProductResponse get(@PathVariable Long id) {
        return productService.findById(id);
    }

    @PostMapping
    @SecurityRequirement(name = OpenApiSecurity.BEARER)
    @ApiErrorResponses.Unauthorized
    @ApiErrorResponses.Forbidden
    @Operation(summary = "Create a product", description = "`price` is an integer in minor units (e.g. cents).")
    @ApiResponse(responseCode = "201", description = "Created; the Location header points to the new product")
    @ApiErrorResponses.BadRequest
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = OpenApiSecurity.BEARER)
    @ApiErrorResponses.Unauthorized
    @ApiErrorResponses.Forbidden
    @Operation(summary = "Replace a product", description = "Full replacement: every field is overwritten.")
    @ApiResponse(responseCode = "200", description = "The updated product")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.NotFound
    @ApiErrorResponses.Conflict
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @SecurityRequirement(name = OpenApiSecurity.BEARER)
    @ApiErrorResponses.Unauthorized
    @ApiErrorResponses.Forbidden
    @Operation(summary = "Delete a product",
            description = "Also removes it from every cart. Existing orders keep their snapshot of the product.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiErrorResponses.NotFound
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
