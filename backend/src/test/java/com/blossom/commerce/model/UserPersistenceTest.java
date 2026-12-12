package com.blossom.commerce.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.blossom.commerce.IntegrationTest;
import com.blossom.commerce.repository.ProductRepository;
import com.blossom.commerce.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Inheritance mappings against the Flyway schema. */
@IntegrationTest
class UserPersistenceTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void usersAreLoadedAsTheSubclassStoredInTheRoleColumn() {
        Long customerId = userRepository.save(new Customer("Ana", "ana-inh@example.com", "hash")).getId();
        Long adminId = userRepository.save(new Admin("Root", "root-inh@example.com", "hash")).getId();
        entityManager.flush();
        entityManager.clear();

        Object role = entityManager.createNativeQuery("select role from users where id = :id")
                .setParameter("id", adminId).getSingleResult();
        assertThat(role).isEqualTo("ADMIN");
        assertThat(userRepository.findById(customerId).orElseThrow()).isInstanceOf(Customer.class);
        assertThat(userRepository.findById(adminId).orElseThrow()).isInstanceOf(Admin.class);
    }

    @Test
    void auditTimestampsComeFromTheMappedSuperclasses() throws InterruptedException {
        Product product = new Product();
        product.setName("Fern");
        product.setPrice(1_000L);
        product.setStock(1);
        product = productRepository.saveAndFlush(product);

        assertThat(product.getCreatedAt()).isNotNull();
        assertThat(product.getUpdatedAt()).isEqualTo(product.getCreatedAt());

        Thread.sleep(2);
        product.setStock(2);
        product = productRepository.saveAndFlush(product);
        assertThat(product.getUpdatedAt()).isAfter(product.getCreatedAt());
    }
}
