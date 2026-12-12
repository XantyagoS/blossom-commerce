package com.blossom.commerce.support;

import com.blossom.commerce.model.Role;
import com.blossom.commerce.model.User;
import com.blossom.commerce.repository.UserRepository;
import com.blossom.commerce.security.TokenService;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Creates users and signs access tokens for integration tests.
 */
@TestComponent
public class TestUsers {

    public static final String PASSWORD = "password123";

    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final String passwordHash;

    public TestUsers(UserRepository userRepository, TokenService tokenService, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.passwordHash = passwordEncoder.encode(PASSWORD);
    }

    public User create(String email, Role role) {
        return userRepository.save(new User("Test " + role, email, passwordHash, role));
    }

    public User customer() {
        return create("customer-" + UUID.randomUUID() + "@test.local", Role.CUSTOMER);
    }

    public User admin() {
        return create("admin-" + UUID.randomUUID() + "@test.local", Role.ADMIN);
    }

    /** Value for the Authorization header. */
    public String bearer(User user) {
        return "Bearer " + tokenService.issue(user).value();
    }

    public String customerBearer() {
        return bearer(customer());
    }

    public String adminBearer() {
        return bearer(admin());
    }
}
