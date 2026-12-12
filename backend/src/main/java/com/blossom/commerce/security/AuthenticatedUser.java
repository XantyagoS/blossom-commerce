package com.blossom.commerce.security;

import com.blossom.commerce.model.Role;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Identity of the caller, read from a validated access token.
 */
public record AuthenticatedUser(Long id, String email, Role role) {

    public static AuthenticatedUser from(Jwt jwt) {
        return new AuthenticatedUser(
                Long.valueOf(jwt.getSubject()),
                jwt.getClaimAsString(TokenService.EMAIL_CLAIM),
                Role.valueOf(jwt.getClaimAsStringList(TokenService.ROLES_CLAIM).get(0)));
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
