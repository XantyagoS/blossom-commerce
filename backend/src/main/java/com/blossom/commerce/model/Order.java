package com.blossom.commerce.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.CREATED;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User customer;

    /** Snapshot of the customer's name and email at checkout. */
    @Column(nullable = false, length = 120)
    private String customerName;

    @Column(nullable = false, length = 160)
    private String customerEmail;

    @Column(nullable = false, length = 300)
    private String shippingAddress;

    /** Order total in minor units of {@link #currency}. */
    @Column(nullable = false)
    private long total;

    /** Currency and decimals in effect at checkout, stored with the order for traceability. */
    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private int currencyDecimals;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    @BatchSize(size = 50)
    private List<OrderItem> items = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private PaymentMethod paymentMethod;

    @Column(length = 40)
    private String paymentReference;

    private Instant paidAt;

    /** Optimistic locking: prevents an order from being paid twice concurrently. */
    @Version
    private Long version;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        createdAt = now();
    }

    /** Adds a line holding a snapshot of the product's current data. */
    public void addItem(Product product, int quantity) {
        OrderItem item = new OrderItem(this, product.getId(), product.getName(), product.getPrice(), quantity);
        items.add(item);
        total = Math.addExact(total, item.getLineTotal());
    }

    /** Registers the payment and moves the order to {@link OrderStatus#PAID}. */
    public void markPaid(PaymentMethod method, String reference, Instant when) {
        if (status != OrderStatus.CREATED) {
            throw new IllegalStateException("Only CREATED orders can be paid; order " + id + " is " + status);
        }
        this.paymentMethod = method;
        this.paymentReference = reference;
        this.paidAt = when;
        this.status = OrderStatus.PAID;
    }

    public int getTotalItems() {
        return items.stream().mapToInt(OrderItem::getQuantity).sum();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public User getCustomer() {
        return customer;
    }

    /** Assigns the owner and snapshots their name and email. */
    public void setCustomer(User customer) {
        this.customer = customer;
        this.customerName = customer.getName();
        this.customerEmail = customer.getEmail();
    }

    public boolean isOwnedBy(Long userId) {
        return customer != null && customer.getId().equals(userId);
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public String getShippingAddress() {
        return shippingAddress;
    }

    public void setShippingAddress(String shippingAddress) {
        this.shippingAddress = shippingAddress;
    }

    public long getTotal() {
        return total;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public String getCurrency() {
        return currency;
    }

    public int getCurrencyDecimals() {
        return currencyDecimals;
    }

    public void setCurrency(String currency, int currencyDecimals) {
        this.currency = currency;
        this.currencyDecimals = currencyDecimals;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Microsecond precision, the finest most databases (e.g. PostgreSQL) store. */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
