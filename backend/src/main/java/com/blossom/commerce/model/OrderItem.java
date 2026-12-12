package com.blossom.commerce.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Order line. Links to the {@link Product} it was bought from and also stores a snapshot of its
 * name and price, so the order does not change if the product is later edited. The link is optional:
 * deleting the product sets it to null (ON DELETE SET NULL) while the snapshot stays.
 */
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Product product;

    @Column(nullable = false, length = 120)
    private String productName;

    /** Unit price in minor units at checkout time. */
    @Column(nullable = false)
    private long unitPrice;

    @Column(nullable = false)
    private int quantity;

    /** Line total in minor units. */
    @Column(nullable = false)
    private long lineTotal;

    protected OrderItem() {
    }

    OrderItem(Order order, Product product, String productName, long unitPrice, int quantity) {
        this.order = order;
        this.product = product;
        this.productName = productName;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.lineTotal = Math.multiplyExact(unitPrice, quantity);
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    /** The product this line was bought from, or null if it has since been deleted. */
    public Product getProduct() {
        return product;
    }

    /** Id of the linked product, or null if it has been deleted. Does not load the product. */
    public Long getProductId() {
        return product == null ? null : product.getId();
    }

    public String getProductName() {
        return productName;
    }

    public long getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public long getLineTotal() {
        return lineTotal;
    }
}
