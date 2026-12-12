package com.blossom.commerce.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Registered shopper: manages their own cart and orders. Created by public registration. */
@Entity
@DiscriminatorValue("CUSTOMER")
public class Customer extends User {

    protected Customer() {
    }

    public Customer(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
    }

    @Override
    public Role getRole() {
        return Role.CUSTOMER;
    }
}
