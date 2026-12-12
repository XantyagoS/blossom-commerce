package com.blossom.commerce.service;

import com.blossom.commerce.dto.PageResponse;
import com.blossom.commerce.dto.ProductRequest;
import com.blossom.commerce.dto.ProductResponse;
import com.blossom.commerce.exception.BusinessException;
import com.blossom.commerce.exception.ResourceNotFoundException;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.CartItemRepository;
import com.blossom.commerce.repository.ProductRepository;
import com.blossom.commerce.repository.ProductSpecifications;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;
    private final CartItemRepository cartItemRepository;

    public ProductService(ProductRepository productRepository, CartItemRepository cartItemRepository) {
        this.productRepository = productRepository;
        this.cartItemRepository = cartItemRepository;
    }

    /**
     * Lists products matching every given filter; null or blank filters are ignored.
     * {@code minPrice} and {@code maxPrice} are in minor units and inclusive.
     */
    public PageResponse<ProductResponse> findAll(String query, String category, Long minPrice, Long maxPrice,
                                                 Pageable pageable) {
        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "minPrice must not be greater than maxPrice");
        }
        Specification<Product> spec = Specification.where(ProductSpecifications.nameContains(query))
                .and(ProductSpecifications.categoryEquals(category))
                .and(ProductSpecifications.priceBetween(minPrice, maxPrice));
        return PageResponse.from(productRepository.findAll(spec, pageable), this::toResponse);
    }

    public List<String> findCategories() {
        return productRepository.findCategories();
    }

    public ProductResponse findById(Long id) {
        return toResponse(getProduct(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = new Product();
        apply(product, request);
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = getProduct(id);
        apply(product, request);
        return toResponse(productRepository.saveAndFlush(product));
    }

    @Transactional
    public void delete(Long id) {
        Product product = getProduct(id);
        // Remove the product from any cart that holds it before deleting it.
        cartItemRepository.deleteByProductId(id);
        productRepository.delete(product);
    }

    Product getProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", id));
    }

    private ProductResponse toResponse(Product product) {
        return ProductResponse.from(product);
    }

    private static void apply(Product product, ProductRequest request) {
        product.setName(request.name().trim());
        product.setDescription(trimToNull(request.description()));
        product.setPrice(request.price());
        product.setStock(request.stock());
        product.setCategory(trimToNull(request.category()));
        product.setImageUrl(trimToNull(request.imageUrl()));
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
