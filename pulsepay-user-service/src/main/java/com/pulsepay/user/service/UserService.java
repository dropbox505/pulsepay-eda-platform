package com.pulsepay.user.service;

import com.pulsepay.user.domain.entity.User;
import com.pulsepay.user.domain.enums.UserStatus;
import com.pulsepay.user.domain.repository.UserRepository;
import com.pulsepay.user.dto.request.ChangePasswordRequest;
import com.pulsepay.user.dto.request.RegisterRequest;
import com.pulsepay.user.dto.request.UpdateProfileRequest;
import com.pulsepay.user.dto.response.UserProfileResponse;
import com.pulsepay.user.event.UserRegisteredEvent;
import com.pulsepay.user.exception.InvalidCredentialsException;
import com.pulsepay.user.exception.UserAlreadyExistsException;
import com.pulsepay.user.exception.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Service providing user registration, profile management, lookup, and password change business logic.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final KafkaNotificationService kafkaNotificationService;

	/** Registers a new user, encodes the password, persists the entity, and publishes a registration event. */
	public User register(RegisterRequest req) {
		if (userRepository.existsByEmail(req.email())) {
			throw new UserAlreadyExistsException("Email already registered: " + req.email());
		}
		if (userRepository.existsByPhoneNumber(req.phoneNumber())) {
			throw new UserAlreadyExistsException("Phone number already registered: " + req.phoneNumber());
		}

		User user = User.builder().firstName(req.firstName()).lastName(req.lastName()).email(req.email().toLowerCase())
				.phoneNumber(req.phoneNumber()).passwordHash(passwordEncoder.encode(req.password()))
				.status(UserStatus.PENDING_VERIFICATION).emailVerified(false).phoneVerified(false).build();

		user = userRepository.save(user);
		log.info("User registered: id={} email={}", user.getId(), user.getEmail());

		kafkaNotificationService.publishUserRegistered(UserRegisteredEvent.builder().userId(user.getId())
				.email(user.getEmail()).phoneNumber(user.getPhoneNumber()).fullName(user.getFullName())
				.registeredAt(Instant.now()).build());

		return user;
	}

	/** Retrieves and returns the profile of the user identified by the given user ID. */
	@Transactional(readOnly = true)
	public UserProfileResponse getProfile(String userId) {
		return UserProfileResponse.from(findById(userId));
	}

	/** Updates the first and/or last name of the user and returns the updated profile response. */
	public UserProfileResponse updateProfile(String userId, UpdateProfileRequest req) {
		User user = findById(userId);

		if (req.firstName() != null && !req.firstName().isBlank()) {
			user.setFirstName(req.firstName());
		}
		if (req.lastName() != null && !req.lastName().isBlank()) {
			user.setLastName(req.lastName());
		}

		user = userRepository.save(user);
		log.info("Profile updated for userId={}", userId);
		return UserProfileResponse.from(user);
	}

	/** Finds a user by their unique ID or throws UserNotFoundException if not found. */
	public User findById(String userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new UserNotFoundException("User not found: " + userId));
	}

	/** Finds a user by their email address (case-insensitive) or throws UserNotFoundException if not found. */
	public User findByEmail(String email) {
		return userRepository.findByEmail(email.toLowerCase())
				.orElseThrow(() -> new UserNotFoundException("No account found for email: " + email));
	}

	/** Finds a user by their phone number or throws UserNotFoundException if not found. */
	public User findByPhoneNumber(String phone) {
		return userRepository.findByPhoneNumber(phone)
				.orElseThrow(() -> new UserNotFoundException("No account found for phone: " + phone));
	}

	/** Verifies the current password and updates it to the new password after confirming the two match. */
	public void changePassword(String userId, ChangePasswordRequest req) {
		if (!req.newPassword().equals(req.confirmPassword())) {
			throw new InvalidCredentialsException("New password and confirmation do not match");
		}
		User user = findById(userId);
		if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
			throw new InvalidCredentialsException("Current password is incorrect");
		}
		user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
		userRepository.save(user);
		log.info("Password changed for userId={}", userId);
	}
}
