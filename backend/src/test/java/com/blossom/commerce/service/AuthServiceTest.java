package com.blossom.commerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.blossom.commerce.dto.AuthResponse;
import com.blossom.commerce.dto.LoginRequest;
import com.blossom.commerce.dto.RegisterRequest;
import com.blossom.commerce.exception.BusinessException;
import com.blossom.commerce.model.Customer;
import com.blossom.commerce.model.Role;
import com.blossom.commerce.model.User;
import com.blossom.commerce.repository.UserRepository;
import com.blossom.commerce.security.TokenService;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final TokenService.IssuedToken TOKEN =
            new TokenService.IssuedToken("jwt-value", Instant.parse("2026-12-12T12:00:00Z"));

    @Mock
    private UserRepository userRepository;

    @Mock
    private TokenService tokenService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, tokenService);
    }

    @Test
    void registerNormalizesEmailHashesPasswordAndCreatesCustomer() {
        when(userRepository.existsByEmail("ana@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User user = inv.getArgument(0);
            user.setId(1L);
            return user;
        });
        when(tokenService.issue(any(User.class))).thenReturn(TOKEN);

        AuthResponse response = authService.register(new RegisterRequest(" Ana ", " Ana@Example.COM ", "s3cure-pass"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("ana@example.com");
        assertThat(saved.getName()).isEqualTo("Ana");
        assertThat(saved).isInstanceOf(Customer.class);
        assertThat(saved.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(saved.getPasswordHash()).isNotEqualTo("s3cure-pass");
        assertThat(passwordEncoder.matches("s3cure-pass", saved.getPasswordHash())).isTrue();
        assertThat(response.accessToken()).isEqualTo("jwt-value");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.user().id()).isEqualTo(1L);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("ana@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("Ana", "ana@example.com", "s3cure-pass")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginIssuesTokenForValidCredentials() {
        User user = user("ana@example.com", "s3cure-pass");
        when(userRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(user));
        when(tokenService.issue(user)).thenReturn(TOKEN);

        AuthResponse response = authService.login(new LoginRequest("ANA@example.com", "s3cure-pass"));

        assertThat(response.accessToken()).isEqualTo("jwt-value");
    }

    @Test
    void loginRejectsWrongPassword() {
        when(userRepository.findByEmail("ana@example.com"))
                .thenReturn(Optional.of(user("ana@example.com", "s3cure-pass")));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@example.com", "wrong")))
                .isInstanceOf(BusinessException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verify(tokenService, never()).issue(any());
    }

    @Test
    void loginRejectsUnknownEmailWithSameMessage() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@example.com", "whatever")))
                .isInstanceOf(BusinessException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
    }

    @Test
    void meFailsWhenUserNoLongerExists() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.me(9L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    private User user(String email, String password) {
        User user = new Customer("Ana", email, passwordEncoder.encode(password));
        user.setId(1L);
        return user;
    }
}
