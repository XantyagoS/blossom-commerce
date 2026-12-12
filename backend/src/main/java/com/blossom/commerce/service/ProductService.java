package com.blossom.commerce.service;

import com.blossom.commerce.dto.PageResponse;
import com.blossom.commerce.dto.ProductRequest;
import com.blossom.commerce.dto.ProductResponse;
import com.blossom.commerce.exception.ResourceNotFoundException;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.CartItemRepository;
import com.blossom.commerce.repository.ProductRepository;
import com.blossom.commerce.repository.ProductSpecifications;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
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

    public PageResponse<ProductResponse> findAll(String query, String category, Pageable pageable) {
        Specification<Product> spec = Specification.where(ProductSpecifications.nameContains(query))
                .and(ProductSpecifications.categoryEquals(category));
        return PageResponse.from(productRepository.findAll(spec, pageable), ProductResponse::from);
    }

    public ProductResponse findById(Long id) {
        return ProductResponse.from(getProduct(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = new Product();
        apply(product, request);
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = getProduct(id);
        apply(product, request);
        return ProductResponse.from(productRepository.saveAndFlush(product));
    }

    @Transactional
    public void delete(Long id) {
        Product product = getProduct(id);
        // Quita el producto de los carritos que lo contengan antes de borrarlo.
        cartItemRepository.deleteByProductId(id);
        productRepository.delete(product);
    }

    Product getProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Producto", id));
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
