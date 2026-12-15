package com.pulsepay.transaction.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Service that manages idempotency keys in Redis to prevent duplicate transaction processing.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IdempotencyService {

    private static final String PREFIX = "idempotency:txn:";
    private static final Duration TTL = Duration.ofHours(24);

    private final RedisTemplate<String, String> redisTemplate;

    /** Retrieves the transaction UUID associated with the given idempotency key from Redis, if present. */
    public Optional<UUID> getExistingTransaction(UUID key) {
        try {
            String val = redisTemplate.opsForValue().get(PREFIX + key);
            return Optional.ofNullable(val).map(UUID::fromString);
        } catch (Exception e) {
            log.warn("Redis unavailable for idempotency check, key={}: {}", key, e.getMessage());
            return Optional.empty();
        }
    }

    /** Stores the idempotency key to transaction ID mapping in Redis with a 24-hour TTL. */
    public void store(UUID key, UUID transactionId) {
        try {
            redisTemplate.opsForValue().set(PREFIX + key, transactionId.toString(), TTL);
        } catch (Exception e) {
            log.warn("Failed to store idempotency key={} in Redis: {}", key, e.getMessage());
        }
    }

    /** Checks whether an idempotency key already exists in Redis without retrieving its value. */
    public boolean exists(UUID key) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(PREFIX + key));
        } catch (Exception e) {
            log.warn("Redis unavailable for exists check, key={}: {}", key, e.getMessage());
            return false;
        }
    }
}
