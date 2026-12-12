package com.blossom.commerce.dto;

import com.blossom.commerce.model.Role;
import com.blossom.commerce.model.User;
import java.time.Instant;

public record UserResponse(Long id, String name, String email, Role role, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(), user.getCreatedAt());
    }
}
