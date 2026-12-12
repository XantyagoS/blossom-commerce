package com.blossom.commerce.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UserTest {

    @Test
    void ofCreatesTheSubclassForEachRole() {
        User customer = User.of(Role.CUSTOMER, "Ana", "ana@example.com", "hash");
        User admin = User.of(Role.ADMIN, "Root", "root@example.com", "hash");

        assertThat(customer).isInstanceOf(Customer.class);
        assertThat(customer.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(admin).isInstanceOf(Admin.class);
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.getName()).isEqualTo("Root");
    }
}
