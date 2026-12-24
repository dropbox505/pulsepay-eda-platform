package com.pulsepay.user.service;

import com.pulsepay.user.dto.request.ChangePasswordRequest;
import com.pulsepay.user.dto.request.RegisterRequest;
import com.pulsepay.user.dto.request.UpdateProfileRequest;
import com.pulsepay.user.dto.response.UserProfileResponse;
import com.pulsepay.user.constants.ApiMessages;
import com.pulsepay.user.entity.User;
import com.pulsepay.user.enums.UserStatus;
import com.pulsepay.user.event.UserRegisteredEvent;
import com.pulsepay.user.event.UserEventMetadata;
import com.pulsepay.user.event.UserUpdatedEvent;
import com.pulsepay.user.exception.InvalidCredentialsException;
import com.pulsepay.user.exception.OtpException;
import com.pulsepay.user.exception.UserAlreadyExistsException;
import com.pulsepay.user.exception.UserNotFoundException;
import com.pulsepay.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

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
	private final RefreshTokenService refreshTokenService;

	/** Registers a new user, encodes the password, persists the entity, and publishes a registration event. */
	public User register(RegisterRequest req) {
		if (userRepository.existsByEmail(req.email())) {
			throw new UserAlreadyExistsException(ApiMessages.EMAIL_ALREADY_REGISTERED.formatted(req.email()));
		}
		if (userRepository.existsByPhoneNumber(req.phoneNumber())) {
			throw new UserAlreadyExistsException(
					ApiMessages.PHONE_ALREADY_REGISTERED.formatted(req.phoneNumber()));
		}

		User user = User.builder().firstName(req.firstName()).lastName(req.lastName()).email(req.email().toLowerCase())
				.phoneNumber(req.phoneNumber()).passwordHash(passwordEncoder.encode(req.password()))
				.status(UserStatus.PENDING_VERIFICATION).emailVerified(Boolean.FALSE).phoneVerified(Boolean.FALSE).build();

		user = userRepository.save(user);
		log.info("User registered: id={} email={}", user.getId(), user.getEmail());

		UserEventMetadata metadata = UserEventMetadata.create(UserRegisteredEvent.EVENT_TYPE);
		kafkaNotificationService.publishUserRegistered(UserRegisteredEvent.builder()
				.eventId(metadata.eventId())
				.eventType(metadata.eventType())
				.eventVersion(metadata.eventVersion())
				.correlationId(metadata.correlationId())
				.userId(user.getId())
				.email(user.getEmail()).phoneNumber(user.getPhoneNumber()).fullName(user.getFullName())
				.occurredAt(metadata.occurredAt()).build());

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
		UserEventMetadata metadata = UserEventMetadata.create(UserUpdatedEvent.EVENT_TYPE);
		kafkaNotificationService.publishUserUpdated(UserUpdatedEvent.builder()
				.eventId(metadata.eventId())
				.eventType(metadata.eventType())
				.eventVersion(metadata.eventVersion())
				.correlationId(metadata.correlationId())
				.userId(user.getId())
				.email(user.getEmail())
				.firstName(user.getFirstName())
				.lastName(user.getLastName())
				.occurredAt(metadata.occurredAt())
				.build());
		return UserProfileResponse.from(user);
	}

	/** Finds a user by their unique ID or throws UserNotFoundException if not found. */
	public User findById(String userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new UserNotFoundException(
						ApiMessages.USER_NOT_FOUND_BY_ID.formatted(userId)));
	}

	/** Finds a user by ID without throwing when no matching user exists. */
	@Transactional(readOnly = true)
	public Optional<User> findOptionalById(String userId) {
		return userRepository.findById(userId);
	}

	/** Finds a user by their email address (case-insensitive) or throws UserNotFoundException if not found. */
	public User findByEmail(String email) {
		return userRepository.findByEmail(email.toLowerCase())
				.orElseThrow(() -> new UserNotFoundException(
						ApiMessages.USER_NOT_FOUND_BY_EMAIL.formatted(email)));
	}

	/** Finds a user by their phone number or throws UserNotFoundException if not found. */
	public User findByPhoneNumber(String phone) {
		return userRepository.findByPhoneNumber(phone)
				.orElseThrow(() -> new UserNotFoundException(
						ApiMessages.USER_NOT_FOUND_BY_PHONE.formatted(phone)));
	}

	/** Marks the current registered email as verified if it still matches the OTP destination. */
	public void markEmailVerified(String userId, String expectedEmail) {
		User user = findById(userId);
		if (!user.getEmail().equalsIgnoreCase(expectedEmail)) {
			throw new OtpException(ApiMessages.OTP_EXPIRED_OR_NOT_FOUND);
		}
		if (user.isEmailVerified()) {
			throw new OtpException(ApiMessages.EMAIL_ALREADY_VERIFIED);
		}
		user.setEmailVerified(Boolean.TRUE);
		userRepository.save(user);
	}

	/** Verifies the current password and updates it to the new password after confirming the two match. */
	public void changePassword(String userId, ChangePasswordRequest req) {
		if (!req.newPassword().equals(req.confirmPassword())) {
			throw new InvalidCredentialsException(ApiMessages.PASSWORDS_DO_NOT_MATCH);
		}
		User user = findById(userId);
		if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
			throw new InvalidCredentialsException(ApiMessages.CURRENT_PASSWORD_INCORRECT);
		}
		user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
		userRepository.save(user);
		refreshTokenService.revokeAllByUser(user);
		log.info("Password changed for userId={}", userId);
	}
}
