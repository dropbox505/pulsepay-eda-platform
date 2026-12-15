package com.pulsepay.user.security;

import com.pulsepay.user.domain.entity.User;
import com.pulsepay.user.domain.enums.UserStatus;
import com.pulsepay.user.domain.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDetailsServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserDetailsServiceImpl userDetailsService;

    private User buildUser(String id, UserStatus status) {
        return User.builder()
                .id(id)
                .passwordHash("hashed-password")
                .status(status)
                .firstName("Test")
                .lastName("User")
                .email("test@example.com")
                .phoneNumber("+1234567890")
                .build();
    }

    @Test
    void loadUserByUsername_active_user_returns_userdetails() {
        User user = buildUser("USER-001", UserStatus.ACTIVE);
        when(userRepository.findById("USER-001")).thenReturn(Optional.of(user));

        UserDetails details = userDetailsService.loadUserByUsername("USER-001");

        assertThat(details.getUsername()).isEqualTo("USER-001");
        assertThat(details.isAccountNonLocked()).isTrue();
        assertThat(details.isEnabled()).isTrue();
    }

    @Test
    void loadUserByUsername_suspended_user_account_locked() {
        User user = buildUser("USER-002", UserStatus.SUSPENDED);
        when(userRepository.findById("USER-002")).thenReturn(Optional.of(user));

        UserDetails details = userDetailsService.loadUserByUsername("USER-002");

        assertThat(details.isAccountNonLocked()).isFalse();
    }

    @Test
    void loadUserByUsername_deleted_user_disabled() {
        User user = buildUser("USER-003", UserStatus.DELETED);
        when(userRepository.findById("USER-003")).thenReturn(Optional.of(user));

        UserDetails details = userDetailsService.loadUserByUsername("USER-003");

        assertThat(details.isEnabled()).isFalse();
    }

    @Test
    void loadUserByUsername_not_found_throws() {
        when(userRepository.findById("USER-999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("USER-999"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessageContaining("USER-999");
    }
}
