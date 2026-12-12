package com.blossom.commerce.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Access token to send as {@code Authorization: Bearer <accessToken>}.
 */
public record AuthResponse(
        String accessToken,
        @Schema(example = "Bearer") String tokenType,
        Instant expiresAt,
        UserResponse user) {
}
