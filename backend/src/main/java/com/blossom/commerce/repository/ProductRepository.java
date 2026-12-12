package com.blossom.commerce.repository;

import com.blossom.commerce.model.Product;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    /** Distinct categories in lower case (the category filter is case-insensitive), sorted. */
    @Query("select distinct lower(p.category) from Product p where p.category is not null order by lower(p.category)")
    List<String> findCategories();
}
