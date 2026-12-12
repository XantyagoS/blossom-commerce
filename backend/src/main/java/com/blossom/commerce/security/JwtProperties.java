package com.blossom.commerce.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param secret     HMAC secret (at least 32 bytes). If blank, a random one is generated at startup,
 *                   which is fine for development but invalidates every token on restart.
 * @param expiration lifetime of an access token
 * @param issuer     value of the {@code iss} claim, checked when decoding
 */
@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(String secret, Duration expiration, String issuer) {

    public JwtProperties {
        if (expiration == null) {
            expiration = Duration.ofHours(2);
        }
        if (issuer == null || issuer.isBlank()) {
            issuer = "blossom-commerce";
        }
    }
}
