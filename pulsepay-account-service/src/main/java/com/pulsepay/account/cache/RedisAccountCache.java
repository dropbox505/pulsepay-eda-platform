package com.pulsepay.account.cache;

import com.pulsepay.account.dto.AccountResponse;
import com.pulsepay.account.interfaces.CachePort;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class RedisAccountCache implements CachePort {

    private static final String ACCOUNT_CACHE_PREFIX = "account:";
    private static final String EVENT_PROCESSED_PREFIX = "event:processed:";
    private static final long ACCOUNT_CACHE_TTL_SECONDS = 3600L;    // 1 hour
    private static final long EVENT_IDEMPOTENCY_TTL_SECONDS = 86400L; // 24 hours

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void cacheAccount(String accountId, AccountResponse account) {
        try {
            String key = ACCOUNT_CACHE_PREFIX + accountId;
            String value = objectMapper.writeValueAsString(account);
            redisTemplate.opsForValue().set(key, value, Duration.ofSeconds(ACCOUNT_CACHE_TTL_SECONDS));
            log.debug("Account cached with key: {}", key);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize account for cache: {}", accountId, e);
        }
    }

    @Override
    public Optional<AccountResponse> getAccountFromCache(String accountId) {
        try {
            String key = ACCOUNT_CACHE_PREFIX + accountId;
            String value = redisTemplate.opsForValue().get(key);
            if (value != null) {
                AccountResponse account = objectMapper.readValue(value, AccountResponse.class);
                log.debug("Cache hit for account: {}", accountId);
                return Optional.of(account);
            }
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize account from cache: {}", accountId, e);
            // Evict corrupted cache entry
            evictAccount(accountId);
        }
        return Optional.empty();
    }

    @Override
    public void evictAccount(String accountId) {
        String key = ACCOUNT_CACHE_PREFIX + accountId;
        Boolean deleted = redisTemplate.delete(key);
        log.debug("Cache eviction for account: {}. Deleted: {}", accountId, deleted);
    }

    @Override
    public boolean isEventProcessed(String eventId) {
        String key = EVENT_PROCESSED_PREFIX + eventId;
        Boolean exists = redisTemplate.hasKey(key);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public void markEventProcessed(String eventId) {
        String key = EVENT_PROCESSED_PREFIX + eventId;
        redisTemplate.opsForValue().set(key, "1", Duration.ofSeconds(EVENT_IDEMPOTENCY_TTL_SECONDS));
        log.debug("Event marked as processed: {}", eventId);
    }

    @Override
    public void put(String key, String value, long ttlSeconds) {
        redisTemplate.opsForValue().set(key, value, Duration.ofSeconds(ttlSeconds));
    }

    @Override
    public Optional<String> get(String key) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(key));
    }

    @Override
    public void delete(String key) {
        redisTemplate.delete(key);
    }
}
