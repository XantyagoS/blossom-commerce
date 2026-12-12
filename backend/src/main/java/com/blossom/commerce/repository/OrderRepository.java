package com.blossom.commerce.repository;

import com.blossom.commerce.model.Order;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<Order> findWithItemsById(Long id);

    Page<Order> findByCustomerEmailIgnoreCase(String customerEmail, Pageable pageable);

    Page<Order> findByCustomerId(Long customerId, Pageable pageable);
}
