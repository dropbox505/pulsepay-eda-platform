package com.pulsepay.transaction.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IdempotencyServiceTest {

    @Mock
    RedisTemplate<String, String> redisTemplate;

    @Mock
    ValueOperations<String, String> valueOperations;

    @InjectMocks
    IdempotencyService service;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void getExistingTransaction_found_returns_uuid() {
        UUID key = UUID.randomUUID();
        UUID txnId = UUID.randomUUID();
        when(valueOperations.get("idempotency:txn:" + key)).thenReturn(txnId.toString());

        Optional<UUID> result = service.getExistingTransaction(key);

        assertThat(result).isPresent().contains(txnId);
    }

    @Test
    void getExistingTransaction_not_found_returns_empty() {
        UUID key = UUID.randomUUID();
        when(valueOperations.get("idempotency:txn:" + key)).thenReturn(null);

        Optional<UUID> result = service.getExistingTransaction(key);

        assertThat(result).isEmpty();
    }

    @Test
    void getExistingTransaction_redis_error_returns_empty() {
        UUID key = UUID.randomUUID();
        when(valueOperations.get(anyString())).thenThrow(new RuntimeException("Redis down"));

        Optional<UUID> result = service.getExistingTransaction(key);

        assertThat(result).isEmpty();
    }

    @Test
    void store_calls_set_with_ttl() {
        UUID key = UUID.randomUUID();
        UUID txnId = UUID.randomUUID();

        service.store(key, txnId);

        verify(valueOperations).set("idempotency:txn:" + key, txnId.toString(), Duration.ofHours(24));
    }

    @Test
    void store_redis_error_swallowed() {
        UUID key = UUID.randomUUID();
        UUID txnId = UUID.randomUUID();
        doThrow(new RuntimeException("Redis down")).when(valueOperations).set(anyString(), anyString(), any(Duration.class));

        // Should not throw
        service.store(key, txnId);
    }

    @Test
    void exists_returns_true() {
        UUID key = UUID.randomUUID();
        when(redisTemplate.hasKey("idempotency:txn:" + key)).thenReturn(Boolean.TRUE);

        assertThat(service.exists(key)).isTrue();
    }

    @Test
    void exists_returns_false_when_null() {
        UUID key = UUID.randomUUID();
        when(redisTemplate.hasKey(anyString())).thenReturn(null);

        assertThat(service.exists(key)).isFalse();
    }

    @Test
    void exists_redis_error_returns_false() {
        UUID key = UUID.randomUUID();
        when(redisTemplate.hasKey(anyString())).thenThrow(new RuntimeException("Redis down"));

        assertThat(service.exists(key)).isFalse();
    }
}
