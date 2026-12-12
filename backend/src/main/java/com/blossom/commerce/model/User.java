package com.blossom.commerce.model;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;

/**
 * Account of the store. Each kind of account is a subclass ({@link Customer}, {@link Admin}) stored in
 * the same {@code users} table: the {@code role} column is the JPA discriminator.
 */
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "role", discriminatorType = DiscriminatorType.STRING, length = 20)
public abstract class User extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    /** Stored lower-cased; unique. */
    @Column(nullable = false, unique = true, length = 160)
    private String email;

    /** BCrypt hash; the plain password is never stored. */
    @Column(nullable = false, length = 100)
    private String passwordHash;

    protected User() {
    }

    protected User(String name, String email, String passwordHash) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    /** Creates the subclass that matches {@code role}. */
    public static User of(Role role, String name, String email, String passwordHash) {
        return switch (role) {
            case CUSTOMER -> new Customer(name, email, passwordHash);
            case ADMIN -> new Admin(name, email, passwordHash);
        };
    }

    /** Role granted to the account; each subclass answers its own. */
    public abstract Role getRole();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }
}
