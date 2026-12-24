package com.pulsepay.user.service;

import com.pulsepay.user.dto.request.ChangePasswordRequest;
import com.pulsepay.user.dto.request.RegisterRequest;
import com.pulsepay.user.dto.request.UpdateProfileRequest;
import com.pulsepay.user.dto.response.UserProfileResponse;
import com.pulsepay.user.entity.User;
import com.pulsepay.user.enums.UserStatus;
import com.pulsepay.user.exception.UserAlreadyExistsException;
import com.pulsepay.user.exception.UserNotFoundException;
import com.pulsepay.user.exception.OtpException;
import com.pulsepay.user.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService Unit Tests")
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private KafkaNotificationService kafkaNotificationService;
    @Mock private RefreshTokenService refreshTokenService;

    @InjectMocks
    private UserService userService;

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private User savedUser() {
        return User.builder()
                .id(UUID.randomUUID().toString())
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@example.com")
                .phoneNumber("+919876543210")
                .passwordHash("$2a$12$hashed-password")
                .status(UserStatus.PENDING_VERIFICATION)
                .emailVerified(false)
                .phoneVerified(false)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    private RegisterRequest validRegisterRequest() {
        return new RegisterRequest(
                "John",
                "Doe",
                "john.doe@example.com",
                "+919876543210",
                "P@ssw0rd1"
        );
    }

    // ─── register ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("register: success → saves user and publishes Kafka event")
    void register_success_savesUserAndPublishesEvent() {
        RegisterRequest req = validRegisterRequest();
        User persistedUser = savedUser();

        when(userRepository.existsByEmail("john.doe@example.com")).thenReturn(false);
        when(userRepository.existsByPhoneNumber("+919876543210")).thenReturn(false);
        when(passwordEncoder.encode("P@ssw0rd1")).thenReturn("$2a$12$hashed-password");
        when(userRepository.save(any(User.class))).thenReturn(persistedUser);
        doNothing().when(kafkaNotificationService).publishUserRegistered(any());

        User result = userService.register(req);

        assertNotNull(result);
        assertEquals(persistedUser.getId(), result.getId());
        verify(userRepository).save(any(User.class));
        verify(kafkaNotificationService).publishUserRegistered(any());
    }

    @Test
    @DisplayName("register: duplicate email → throws UserAlreadyExistsException")
    void register_duplicateEmail_throwsUserAlreadyExistsException() {
        RegisterRequest req = validRegisterRequest();

        when(userRepository.existsByEmail("john.doe@example.com")).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () -> userService.register(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("register: duplicate phone → throws UserAlreadyExistsException")
    void register_duplicatePhone_throwsUserAlreadyExistsException() {
        RegisterRequest req = validRegisterRequest();

        when(userRepository.existsByEmail("john.doe@example.com")).thenReturn(false);
        when(userRepository.existsByPhoneNumber("+919876543210")).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () -> userService.register(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("register: email is stored lower-cased")
    void register_emailStoredLowercase() {
        RegisterRequest req = new RegisterRequest(
                "John", "Doe", "JOHN.DOE@EXAMPLE.COM", "+919876543210", "P@ssw0rd1");
        User persistedUser = savedUser();

        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(userRepository.existsByPhoneNumber("+919876543210")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenReturn(persistedUser);
        doNothing().when(kafkaNotificationService).publishUserRegistered(any());

        userService.register(req);

        verify(userRepository).save(argThat(u -> "john.doe@example.com".equals(u.getEmail())));
    }

    // ─── getProfile ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("getProfile: existing user → returns UserProfileResponse")
    void getProfile_existingUser_returnsProfile() {
        User user = savedUser();
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        UserProfileResponse profile = userService.getProfile(user.getId());

        assertNotNull(profile);
        assertEquals(user.getId(), profile.id());
        assertEquals(user.getFirstName(), profile.firstName());
        assertEquals(user.getLastName(), profile.lastName());
        assertEquals(user.getEmail(), profile.email());
    }

    @Test
    @DisplayName("getProfile: unknown userId → throws UserNotFoundException")
    void getProfile_unknownUser_throwsUserNotFoundException() {
        when(userRepository.findById("non-existent-id")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> userService.getProfile("non-existent-id"));
    }

    // ─── updateProfile ───────────────────────────────────────────────────────

    @Test
    @DisplayName("updateProfile: updates firstName and lastName")
    void updateProfile_updatesFirstAndLastName() {
        User user = savedUser();
        UpdateProfileRequest req = new UpdateProfileRequest("Jane", "Smith");
        User updatedUser = User.builder()
                .id(user.getId())
                .firstName("Jane")
                .lastName("Smith")
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .passwordHash(user.getPasswordHash())
                .status(user.getStatus())
                .emailVerified(user.isEmailVerified())
                .phoneVerified(user.isPhoneVerified())
                .createdAt(user.getCreatedAt())
                .updatedAt(Instant.now())
                .build();

        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(updatedUser);

        UserProfileResponse result = userService.updateProfile(user.getId(), req);

        assertNotNull(result);
        assertEquals("Jane", result.firstName());
        assertEquals("Smith", result.lastName());
        verify(kafkaNotificationService).publishUserUpdated(argThat(event ->
                event.userId().equals(user.getId())
                        && event.eventType().equals("USER_UPDATED")
                        && event.eventVersion() == 1));
    }

    @Test
    @DisplayName("updateProfile: null/blank firstName is ignored")
    void updateProfile_nullFirstName_isIgnored() {
        User user = savedUser();
        UpdateProfileRequest req = new UpdateProfileRequest(null, "Smith");

        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);

        userService.updateProfile(user.getId(), req);

        // firstName was not changed on the entity; original value persists
        verify(userRepository).save(argThat(u -> "John".equals(u.getFirstName())));
    }

    // ─── findByEmail ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("findByEmail: existing email → returns User")
    void findByEmail_existingEmail_returnsUser() {
        User user = savedUser();
        when(userRepository.findByEmail("john.doe@example.com")).thenReturn(Optional.of(user));

        User result = userService.findByEmail("john.doe@example.com");
        assertEquals(user.getId(), result.getId());
    }

    @Test
    @DisplayName("findByEmail: unknown email → throws UserNotFoundException")
    void findByEmail_unknown_throwsUserNotFoundException() {
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        assertThrows(UserNotFoundException.class, () -> userService.findByEmail("none@example.com"));
    }

    @Test
    @DisplayName("findByEmail: lookups are case-normalised to lower-case")
    void findByEmail_normalisesToLowerCase() {
        User user = savedUser();
        when(userRepository.findByEmail("john.doe@example.com")).thenReturn(Optional.of(user));

        userService.findByEmail("JOHN.DOE@EXAMPLE.COM");

        verify(userRepository).findByEmail("john.doe@example.com");
    }

    @Test
    @DisplayName("markEmailVerified: changes email verification without changing phone verification")
    void markEmailVerified_preservesPhoneVerificationState() {
        User user = savedUser();
        user.setPhoneVerified(true);
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);

        userService.markEmailVerified(user.getId(), user.getEmail());

        assertTrue(user.isEmailVerified());
        assertTrue(user.isPhoneVerified());
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("markEmailVerified: address mismatch rejects verification")
    void markEmailVerified_addressChanged_rejectsVerification() {
        User user = savedUser();
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        assertThrows(OtpException.class,
                () -> userService.markEmailVerified(user.getId(), "changed@example.com"));
        assertFalse(user.isEmailVerified());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("changePassword: revokes refresh sessions after changing the password")
    void changePassword_revokesRefreshSessions() {
        User user = savedUser();
        ChangePasswordRequest req = new ChangePasswordRequest(
                "CurrentP@ss1", "NewP@ssw0rd1", "NewP@ssw0rd1");
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())).thenReturn(true);
        when(passwordEncoder.encode(req.newPassword())).thenReturn("new-password-hash");

        userService.changePassword(user.getId(), req);

        verify(userRepository).save(user);
        verify(refreshTokenService).revokeAllByUser(user);
    }

    @Test
    @DisplayName("changing a user's email resets its email verification state")
    void setEmail_changedAddressResetsEmailVerification() {
        User user = savedUser();
        user.setEmailVerified(true);

        user.setEmail("new@example.com");

        assertFalse(user.isEmailVerified());
        assertFalse(user.isPhoneVerified());
    }

    // ─── findByPhoneNumber ───────────────────────────────────────────────────

    @Test
    @DisplayName("findByPhoneNumber: existing phone → returns User")
    void findByPhoneNumber_existing_returnsUser() {
        User user = savedUser();
        when(userRepository.findByPhoneNumber("+919876543210")).thenReturn(Optional.of(user));

        User result = userService.findByPhoneNumber("+919876543210");
        assertEquals(user.getId(), result.getId());
    }

    @Test
    @DisplayName("findByPhoneNumber: unknown phone → throws UserNotFoundException")
    void findByPhoneNumber_unknown_throwsUserNotFoundException() {
        when(userRepository.findByPhoneNumber(anyString())).thenReturn(Optional.empty());
        assertThrows(UserNotFoundException.class, () -> userService.findByPhoneNumber("+910000000000"));
    }

    // ─── register: Kafka throws ───────────────────────────────────────────────

    @Test
    @DisplayName("register: if Kafka publish throws, exception propagates (no try-catch in production code)")
    void register_kafkaPublishThrows_exceptionPropagates() {
        RegisterRequest req = validRegisterRequest();
        User persistedUser = savedUser();

        when(userRepository.existsByEmail("john.doe@example.com")).thenReturn(false);
        when(userRepository.existsByPhoneNumber("+919876543210")).thenReturn(false);
        when(passwordEncoder.encode("P@ssw0rd1")).thenReturn("$2a$12$hashed-password");
        when(userRepository.save(any(User.class))).thenReturn(persistedUser);
        doThrow(new RuntimeException("Kafka broker unavailable"))
                .when(kafkaNotificationService).publishUserRegistered(any());

        // save() is called before the Kafka publish; the exception propagates to the caller
        assertThrows(RuntimeException.class, () -> userService.register(req));
        verify(userRepository).save(any(User.class));
    }

    // ─── updateProfile: both fields null ─────────────────────────────────────

    @Test
    @DisplayName("updateProfile: both firstName and lastName null → original field values are preserved")
    void updateProfile_bothFieldsNull_originalDataPreserved() {
        User user = savedUser();
        UpdateProfileRequest req = new UpdateProfileRequest(null, null);

        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);

        userService.updateProfile(user.getId(), req);

        // Neither setter invoked; builder values from savedUser() ("John" / "Doe") remain
        verify(userRepository).save(argThat(u ->
                "John".equals(u.getFirstName()) && "Doe".equals(u.getLastName())));
    }

    // ─── updateProfile: user not found ───────────────────────────────────────

    @Test
    @DisplayName("updateProfile: unknown userId → throws UserNotFoundException, no save attempted")
    void updateProfile_userNotFound_throwsUserNotFoundException() {
        when(userRepository.findById("non-existent")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class,
                () -> userService.updateProfile("non-existent",
                        new UpdateProfileRequest("Jane", "Smith")));
        verify(userRepository, never()).save(any());
    }

    // ─── getProfile: status and createdAt in response ────────────────────────

    @Test
    @DisplayName("getProfile: response includes status and createdAt mapped from entity")
    void getProfile_includesStatusAndCreatedAt() {
        User user = savedUser();
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        UserProfileResponse profile = userService.getProfile(user.getId());

        assertNotNull(profile.status(), "status must not be null in profile response");
        assertNotNull(profile.createdAt(), "createdAt must not be null in profile response");
        assertEquals(user.getStatus().name(), profile.status());
        assertEquals(user.getCreatedAt(), profile.createdAt());
    }

    // ─── findById ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("findById: existing id → returns User")
    void findById_existingId_returnsUser() {
        User user = savedUser();
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        User result = userService.findById(user.getId());

        assertNotNull(result);
        assertEquals(user.getId(), result.getId());
    }

    @Test
    @DisplayName("findById: unknown id → throws UserNotFoundException")
    void findById_unknownId_throwsUserNotFoundException() {
        when(userRepository.findById("unknown-id")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> userService.findById("unknown-id"));
    }
}
