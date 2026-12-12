package com.blossom.commerce.controller;

import com.blossom.commerce.dto.AuthResponse;
import com.blossom.commerce.dto.LoginRequest;
import com.blossom.commerce.dto.RegisterRequest;
import com.blossom.commerce.dto.UserResponse;
import com.blossom.commerce.security.AuthenticatedUser;
import com.blossom.commerce.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Registration and login. Send the returned token as "
        + "`Authorization: Bearer <accessToken>`.")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a customer account", description = "Returns an access token for the new user.")
    @ApiResponse(responseCode = "201", description = "Account created")
    @ApiErrorResponses.BadRequest
    @ApiResponse(responseCode = "409", description = "Email already registered")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Log in", description = "Exchanges email and password for an access token.")
    @ApiResponse(responseCode = "200", description = "Authenticated")
    @ApiErrorResponses.BadRequest
    @ApiErrorResponses.Unauthorized
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    @Operation(summary = "Current user")
    @SecurityRequirement(name = OpenApiSecurity.BEARER)
    @ApiResponse(responseCode = "200", description = "The authenticated user")
    @ApiErrorResponses.Unauthorized
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return authService.me(AuthenticatedUser.from(jwt).id());
    }
}
