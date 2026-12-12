package com.blossom.commerce.controller;

import com.blossom.commerce.exception.BusinessException;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

/**
 * Limits the {@code sort} parameter of a listing to a fixed set of properties, so clients cannot
 * sort by internal fields (e.g. {@code version}) or by unindexed paths through associations.
 */
final class SortWhitelist {

    private final Set<String> allowed;

    private SortWhitelist(Set<String> allowed) {
        this.allowed = allowed;
    }

    static SortWhitelist of(String... properties) {
        return new SortWhitelist(Set.of(properties));
    }

    /** Returns the pageable unchanged, or throws a 400 naming the first property that is not allowed. */
    Pageable check(Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "Cannot sort by property '"
                        + order.getProperty() + "'; allowed: " + String.join(", ", new TreeSet<>(allowed)));
            }
        }
        return pageable;
    }
}
