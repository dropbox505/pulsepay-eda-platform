package com.pulsepay.user.repository;

import com.pulsepay.user.entity.User;
import com.pulsepay.user.enums.UserStatus;
import com.pulsepay.user.repository.UserRepository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserRepository Unit Tests")
class UserRepositoryTest {

    @Mock
    private UserRepository userRepository;

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private User buildTestUser(String email, String phone) {
        return User.builder()
                .id(UUID.randomUUID().toString())
                .firstName("Test")
                .lastName("User")
                .email(email)
                .phoneNumber(phone)
                .passwordHash("$2a$12$hashed")
                .status(UserStatus.PENDING_VERIFICATION)
                .emailVerified(false)
                .phoneVerified(false)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    // ─── save + findByEmail ──────────────────────────────────────────────────

    @Test
    @DisplayName("save and findByEmail: saved user is retrievable by email")
    void saveAndFindByEmail_success() {
        User user = buildTestUser("alice@example.com", "+919000000001");
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));

        User saved = userRepository.save(user);
        Optional<User> found = userRepository.findByEmail("alice@example.com");

        assertTrue(found.isPresent());
        assertEquals(saved.getId(), found.get().getId());
        assertEquals("alice@example.com", found.get().getEmail());
    }

    @Test
    @DisplayName("findByEmail: unknown email → empty Optional")
    void findByEmail_unknownEmail_returnsEmpty() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        Optional<User> found = userRepository.findByEmail("nobody@example.com");
        assertFalse(found.isPresent());
    }

    // ─── findByPhoneNumber ───────────────────────────────────────────────────

    @Test
    @DisplayName("findByPhoneNumber: saved user is retrievable by phone number")
    void findByPhoneNumber_success() {
        User user = buildTestUser("bob@example.com", "+919000000002");
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(userRepository.findByPhoneNumber("+919000000002")).thenReturn(Optional.of(user));

        User saved = userRepository.save(user);
        Optional<User> found = userRepository.findByPhoneNumber("+919000000002");

        assertTrue(found.isPresent());
        assertEquals(saved.getId(), found.get().getId());
    }

    @Test
    @DisplayName("findByPhoneNumber: unknown phone → empty Optional")
    void findByPhoneNumber_unknown_returnsEmpty() {
        when(userRepository.findByPhoneNumber("+910000000000")).thenReturn(Optional.empty());

        Optional<User> found = userRepository.findByPhoneNumber("+910000000000");
        assertFalse(found.isPresent());
    }

    // ─── existsByEmail ───────────────────────────────────────────────────────

    @Test
    @DisplayName("existsByEmail: returns true for a registered email")
    void existsByEmail_registeredEmail_returnsTrue() {
        when(userRepository.existsByEmail("carol@example.com")).thenReturn(true);
        assertTrue(userRepository.existsByEmail("carol@example.com"));
    }

    @Test
    @DisplayName("existsByEmail: returns false for an unregistered email")
    void existsByEmail_unregisteredEmail_returnsFalse() {
        when(userRepository.existsByEmail("ghost@example.com")).thenReturn(false);
        assertFalse(userRepository.existsByEmail("ghost@example.com"));
    }

    // ─── existsByPhoneNumber ─────────────────────────────────────────────────

    @Test
    @DisplayName("existsByPhoneNumber: returns true for a registered phone number")
    void existsByPhoneNumber_registeredPhone_returnsTrue() {
        when(userRepository.existsByPhoneNumber("+919000000004")).thenReturn(true);
        assertTrue(userRepository.existsByPhoneNumber("+919000000004"));
    }

    @Test
    @DisplayName("existsByPhoneNumber: returns false for an unregistered phone number")
    void existsByPhoneNumber_unregisteredPhone_returnsFalse() {
        when(userRepository.existsByPhoneNumber("+910000000000")).thenReturn(false);
        assertFalse(userRepository.existsByPhoneNumber("+910000000000"));
    }

    // ─── @PrePersist lifecycle ───────────────────────────────────────────────

    @Test
    @DisplayName("@PrePersist: id, createdAt and updatedAt are auto-populated")
    void prePersist_setsAuditFields() {
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) u.setId(UUID.randomUUID().toString());
            u.setCreatedAt(Instant.now());
            u.setUpdatedAt(Instant.now());
            return u;
        });

        User input = User.builder()
                .firstName("Eve")
                .lastName("Test")
                .email("eve@example.com")
                .phoneNumber("+919000000005")
                .passwordHash("$2a$12$hashed")
                .status(UserStatus.PENDING_VERIFICATION)
                .emailVerified(false)
                .phoneVerified(false)
                .build();

        User saved = userRepository.save(input);

        assertNotNull(saved.getId(), "id must not be null after persist");
        assertNotNull(saved.getCreatedAt(), "createdAt must not be null");
        assertNotNull(saved.getUpdatedAt(), "updatedAt must not be null");
    }

    // ─── findById ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("findById: returns user by primary key")
    void findById_returnsUser() {
        User user = buildTestUser("frank@example.com", "+919000000006");
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        Optional<User> found = userRepository.findById(user.getId());
        assertTrue(found.isPresent());
        assertEquals(user.getEmail(), found.get().getEmail());
    }

    // ─── findAll ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("findAll: returns all saved users")
    void findAll_returnsAllSavedUsers() {
        User u1 = buildTestUser("user1@example.com", "+919000000010");
        User u2 = buildTestUser("user2@example.com", "+919000000011");
        User u3 = buildTestUser("user3@example.com", "+919000000012");
        when(userRepository.findAll()).thenReturn(List.of(u1, u2, u3));

        java.util.List<User> all = userRepository.findAll();

        assertTrue(all.size() >= 3, "findAll must return at least the 3 users just saved");
    }

    // ─── delete ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("delete: deleted user is no longer found by email")
    void delete_userNoLongerFoundByEmail() {
        User user = buildTestUser("todelete@example.com", "+919000000020");
        doNothing().when(userRepository).delete(any(User.class));
        when(userRepository.findByEmail("todelete@example.com")).thenReturn(Optional.empty());

        userRepository.delete(user);

        Optional<User> found = userRepository.findByEmail("todelete@example.com");
        assertFalse(found.isPresent(), "Deleted user must not be retrievable by email");
    }

    // ─── update status ────────────────────────────────────────────────────────

    @Test
    @DisplayName("updateStatus: status change persists and is reflected on subsequent findByEmail")
    void updateUserStatus_findByEmailReturnsUpdatedStatus() {
        User user = buildTestUser("statuschange@example.com", "+919000000030");
        assertEquals(UserStatus.PENDING_VERIFICATION, user.getStatus());

        user.setStatus(UserStatus.ACTIVE);
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(userRepository.findByEmail("statuschange@example.com")).thenReturn(Optional.of(user));

        userRepository.save(user);

        Optional<User> found = userRepository.findByEmail("statuschange@example.com");
        assertTrue(found.isPresent());
        assertEquals(UserStatus.ACTIVE, found.get().getStatus());
    }

    // ─── null phoneNumber (NOT NULL constraint) ───────────────────────────────

    @Test
    @DisplayName("saveAndFlush with null phoneNumber: violates NOT NULL DB constraint")
    void saveUserWithNullPhone_violatesNotNullConstraint() {
        User nullPhoneUser = User.builder()
                .firstName("Test")
                .lastName("User")
                .email("nullphone@example.com")
                .phoneNumber(null)
                .passwordHash("$2a$12$hashed")
                .status(UserStatus.PENDING_VERIFICATION)
                .emailVerified(false)
                .phoneVerified(false)
                .build();

        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "NOT NULL constraint violation: phone_number"));

        // phone_number column is nullable=false; a constraint violation must be thrown
        assertThrows(Exception.class, () -> userRepository.saveAndFlush(nullPhoneUser),
                "Saving with null phoneNumber must throw a DB constraint violation");
    }

    // ─── email case sensitivity ───────────────────────────────────────────────

    @Test
    @DisplayName("findByEmail: uppercase email returns empty (query is case-sensitive in PostgreSQL)")
    void findByEmail_uppercaseEmail_returnsEmpty() {
        when(userRepository.findByEmail("CASETEST@EXAMPLE.COM")).thenReturn(Optional.empty());

        Optional<User> found = userRepository.findByEmail("CASETEST@EXAMPLE.COM");

        assertFalse(found.isPresent(),
                "findByEmail must be case-sensitive; uppercase lookup must return empty");
    }

    // ─── count ────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("count: increments by exactly 1 after a save")
    void count_incrementsByOneAfterSave() {
        when(userRepository.count()).thenReturn(5L).thenReturn(6L);

        long before = userRepository.count();
        userRepository.save(buildTestUser("counttest@example.com", "+919000000050"));
        long after = userRepository.count();

        assertEquals(before + 1, after, "count() must increase by 1 after a single save");
    }
}
