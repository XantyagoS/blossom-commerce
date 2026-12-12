package com.blossom.commerce.model;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;

/**
 * Adds {@code updatedAt} to {@link AuditableEntity}: set on insert, refreshed on every update
 * and on {@link #touch()} for changes Hibernate does not see as an update of the row itself
 * (e.g. items added to a collection).
 */
@MappedSuperclass
public abstract class UpdatableEntity extends AuditableEntity {

    @Column(nullable = false)
    private Instant updatedAt;

    /** Runs after {@link AuditableEntity#stampCreatedAt()} (superclass callbacks go first). */
    @PrePersist
    void stampUpdatedAtOnCreate() {
        updatedAt = getCreatedAt();
    }

    @PreUpdate
    void stampUpdatedAt() {
        touch();
    }

    public void touch() {
        updatedAt = now();
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
