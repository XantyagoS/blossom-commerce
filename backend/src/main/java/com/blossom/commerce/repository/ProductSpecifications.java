package com.blossom.commerce.repository;

import com.blossom.commerce.model.Product;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/**
 * Filtros opcionales para el listado de productos.
 */
public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> nameContains(String query) {
        if (!StringUtils.hasText(query)) {
            return null;
        }
        String pattern = "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, cq, cb) -> cb.like(cb.lower(root.get("name")), pattern);
    }

    public static Specification<Product> categoryEquals(String category) {
        if (!StringUtils.hasText(category)) {
            return null;
        }
        String value = category.trim().toLowerCase(Locale.ROOT);
        return (root, cq, cb) -> cb.equal(cb.lower(root.get("category")), value);
    }
}
