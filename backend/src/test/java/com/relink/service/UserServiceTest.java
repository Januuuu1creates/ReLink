package com.relink.service;

import com.relink.dto.RegisterRequest;
import com.relink.dto.UserResponse;
import com.relink.exception.DuplicateEmailException;
import com.relink.exception.InvalidRoleException;
import com.relink.model.User;
import com.relink.model.UserRole;
import com.relink.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @InjectMocks
    private UserService userService;

    @Test
    void registerHashesPasswordWithBCryptAndReturnsSafeResponse() {
        RegisterRequest request = new RegisterRequest(
                "Asha Verma",
                "Asha@Example.org",
                "WinterRelief2026!",
                "9876543210",
                UserRole.DONOR
        );

        when(userRepository.existsByEmail("asha@example.org")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());

        User saved = userCaptor.getValue();
        assertThat(saved.getEmail()).isEqualTo("asha@example.org");
        assertThat(saved.getPassword()).isNotEqualTo("WinterRelief2026!");
        assertThat(passwordEncoder.matches("WinterRelief2026!", saved.getPassword())).isTrue();

        assertThat(response.fullName()).isEqualTo("Asha Verma");
        assertThat(response.email()).isEqualTo("asha@example.org");
        assertThat(response.role()).isEqualTo(UserRole.DONOR);
    }

    @Test
    void registerThrowsDuplicateEmailExceptionWhenEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest(
                "Asha Verma",
                "asha@example.org",
                "WinterRelief2026!",
                "9876543210",
                UserRole.NGO
        );

        when(userRepository.existsByEmail("asha@example.org")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessageContaining("asha@example.org");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerRejectsAdminRoleInServiceLayer() {
        RegisterRequest request = new RegisterRequest(
                "Admin Attempt",
                "admin@relink.org",
                "WinterRelief2026!",
                "9876543210",
                UserRole.ADMIN
        );

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(InvalidRoleException.class)
                .hasMessageContaining("ADMIN");

        verify(userRepository, never()).existsByEmail(any());
        verify(userRepository, never()).save(any(User.class));
    }
}
