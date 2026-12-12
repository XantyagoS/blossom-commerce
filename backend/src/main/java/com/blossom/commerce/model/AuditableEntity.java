package com.blossom.commerce.model;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Base class of every aggregate root: stamps {@code createdAt} on insert.
 * Mapped superclass, so each subclass keeps its own table and its own id strategy.
 */
@MappedSuperclass
public abstract class AuditableEntity {

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void stampCreatedAt() {
        createdAt = now();
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Microsecond precision, the finest most databases (e.g. PostgreSQL) store. */
    protected static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
