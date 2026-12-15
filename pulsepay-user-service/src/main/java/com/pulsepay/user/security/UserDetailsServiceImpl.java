package com.pulsepay.user.security;

import com.pulsepay.user.domain.entity.User;
import com.pulsepay.user.domain.enums.UserStatus;
import com.pulsepay.user.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Spring Security UserDetailsService that loads user details by user ID for JWT-based authentication.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserRepository userRepository;

    /** Loads a UserDetails instance by user ID, setting account-locked and disabled flags from the user's status. */
    @Override
    public UserDetails loadUserByUsername(String userId) throws UsernameNotFoundException {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userId));

        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getId())
                .password(user.getPasswordHash())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .accountExpired(false)
                .accountLocked(user.getStatus() == UserStatus.SUSPENDED)
                .credentialsExpired(false)
                .disabled(user.getStatus() == UserStatus.DELETED)
                .build();
    }
}
