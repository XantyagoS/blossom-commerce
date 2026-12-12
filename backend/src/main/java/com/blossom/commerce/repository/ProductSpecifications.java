package com.blossom.commerce.repository;

import com.blossom.commerce.model.Product;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/**
 * Optional filters for the product listing.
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

    /** Price in minor units within [min, max]; either bound may be null (open range). */
    public static Specification<Product> priceBetween(Long min, Long max) {
        if (min == null && max == null) {
            return null;
        }
        if (max == null) {
            return (root, cq, cb) -> cb.greaterThanOrEqualTo(root.get("price"), min);
        }
        if (min == null) {
            return (root, cq, cb) -> cb.lessThanOrEqualTo(root.get("price"), max);
        }
        return (root, cq, cb) -> cb.between(root.get("price"), min, max);
    }
}
