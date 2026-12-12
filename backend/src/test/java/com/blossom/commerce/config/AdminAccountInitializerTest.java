package com.blossom.commerce.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.blossom.commerce.model.Admin;
import com.blossom.commerce.model.Role;
import com.blossom.commerce.model.User;
import com.blossom.commerce.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdminAccountInitializerTest {

    @Mock
    private UserRepository userRepository;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Test
    void createsAdminWhenConfiguredAndMissing() {
        when(userRepository.existsByEmail("admin@shop.test")).thenReturn(false);

        initializer(" Admin@Shop.test ", "admin-pass-123").afterSingletonsInstantiated();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue()).isInstanceOf(Admin.class);
        assertThat(captor.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(captor.getValue().getEmail()).isEqualTo("admin@shop.test");
        assertThat(encoder.matches("admin-pass-123", captor.getValue().getPasswordHash())).isTrue();
    }

    @Test
    void skipsWhenNotConfigured() {
        initializer("", "").afterSingletonsInstantiated();

        verify(userRepository, never()).save(any());
    }

    @Test
    void skipsWhenAccountAlreadyExists() {
        when(userRepository.existsByEmail("admin@shop.test")).thenReturn(true);

        initializer("admin@shop.test", "admin-pass-123").afterSingletonsInstantiated();

        verify(userRepository, never()).save(any());
    }

    @Test
    void rejectsShortPassword() {
        assertThatThrownBy(() -> initializer("admin@shop.test", "short").afterSingletonsInstantiated())
                .isInstanceOf(IllegalStateException.class);
    }

    private AdminAccountInitializer initializer(String email, String password) {
        return new AdminAccountInitializer(userRepository, encoder, email, password, "Store Admin");
    }
}
