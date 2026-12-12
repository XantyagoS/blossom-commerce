package com.blossom.commerce.model;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Store administrator: manages the catalog and can see every order. Never created by public registration. */
@Entity
@DiscriminatorValue("ADMIN")
public class Admin extends User {

    protected Admin() {
    }

    public Admin(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
    }

    @Override
    public Role getRole() {
        return Role.ADMIN;
    }
}
