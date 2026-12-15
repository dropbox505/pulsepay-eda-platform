package com.pulsepay.account.infrastructure.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Resilience4j configuration providing circuit breaker, retry, and rate limiter beans for Kafka and Redis operations.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class Resilience4jConfig {

    // === Circuit Breaker Beans ===

    /** Creates a CircuitBreakerRegistry with a default count-based sliding window configuration. */
    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        CircuitBreakerConfig defaultConfig = CircuitBreakerConfig.custom()
            .failureRateThreshold(50)                      // Open when 50% of calls fail
            .slowCallRateThreshold(80)                     // Open when 80% are slow
            .slowCallDurationThreshold(Duration.ofSeconds(2))
            .waitDurationInOpenState(Duration.ofSeconds(30))
            .permittedNumberOfCallsInHalfOpenState(5)
            .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
            .slidingWindowSize(10)
            .minimumNumberOfCalls(5)
            .recordExceptions(Exception.class)
            .build();

        return CircuitBreakerRegistry.of(defaultConfig);
    }

    /** Creates a circuit breaker for Kafka publisher calls with a 60-second open-state wait. */
    @Bean
    public CircuitBreaker kafkaCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig kafkaConfig = CircuitBreakerConfig.custom()
            .failureRateThreshold(60)
            .waitDurationInOpenState(Duration.ofSeconds(60))
            .permittedNumberOfCallsInHalfOpenState(3)
            .slidingWindowSize(20)
            .minimumNumberOfCalls(5)
            .build();

        return registry.circuitBreaker("kafka-publisher", kafkaConfig);
    }

    /** Creates a circuit breaker for Redis cache operations with a 10-second open-state wait. */
    @Bean
    public CircuitBreaker redisCircuitBreaker(CircuitBreakerRegistry registry) {
        CircuitBreakerConfig redisConfig = CircuitBreakerConfig.custom()
            .failureRateThreshold(70)
            .waitDurationInOpenState(Duration.ofSeconds(10))
            .permittedNumberOfCallsInHalfOpenState(5)
            .slidingWindowSize(10)
            .minimumNumberOfCalls(3)
            .build();

        return registry.circuitBreaker("redis-cache", redisConfig);
    }

    // === Retry Beans ===

    /** Creates a RetryRegistry with a default 3-attempt configuration and 500ms wait between retries. */
    @Bean
    public RetryRegistry retryRegistry() {
        RetryConfig defaultConfig = RetryConfig.custom()
            .maxAttempts(3)
            .waitDuration(Duration.ofMillis(500))
            .retryOnException(e -> !(e instanceof IllegalArgumentException))
            .build();

        return RetryRegistry.of(defaultConfig);
    }

    /** Creates a retry policy for Kafka publish operations ignoring domain-specific non-retriable exceptions. */
    @Bean
    public Retry kafkaRetry(RetryRegistry registry) {
        RetryConfig kafkaRetryConfig = RetryConfig.custom()
            .maxAttempts(3)
            .waitDuration(Duration.ofMillis(1000))
            .retryExceptions(Exception.class)
            .ignoreExceptions(
                com.pulsepay.account.domain.exception.AccountNotFoundException.class,
                com.pulsepay.account.domain.exception.DuplicateAccountException.class
            )
            .build();

        return registry.retry("kafka-publish", kafkaRetryConfig);
    }

    /** Creates a retry policy for transient database access failures with a 300ms backoff. */
    @Bean
    public Retry databaseRetry(RetryRegistry registry) {
        RetryConfig dbRetryConfig = RetryConfig.custom()
            .maxAttempts(3)
            .waitDuration(Duration.ofMillis(300))
            .retryExceptions(org.springframework.dao.TransientDataAccessException.class)
            .build();

        return registry.retry("database-operation", dbRetryConfig);
    }

    // === Rate Limiter Beans ===

    /** Creates a RateLimiterRegistry with a default 100 requests-per-second configuration. */
    @Bean
    public RateLimiterRegistry rateLimiterRegistry() {
        RateLimiterConfig defaultConfig = RateLimiterConfig.custom()
            .limitForPeriod(100)                            // 100 requests per period
            .limitRefreshPeriod(Duration.ofSeconds(1))     // 1 second period
            .timeoutDuration(Duration.ofMillis(500))        // Wait up to 500ms
            .build();

        return RateLimiterRegistry.of(defaultConfig);
    }

    /** Creates a rate limiter restricting OTP generation requests to 5 per minute per period. */
    @Bean
    public RateLimiter otpRateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig otpConfig = RateLimiterConfig.custom()
            .limitForPeriod(5)                              // 5 OTP requests per minute
            .limitRefreshPeriod(Duration.ofMinutes(1))
            .timeoutDuration(Duration.ofMillis(0))          // Fail immediately if rate limited
            .build();

        return registry.rateLimiter("otp-request", otpConfig);
    }

    /** Creates a rate limiter restricting account opening requests to 10 per minute. */
    @Bean
    public RateLimiter accountOpeningRateLimiter(RateLimiterRegistry registry) {
        RateLimiterConfig accountConfig = RateLimiterConfig.custom()
            .limitForPeriod(10)                             // 10 account openings per minute
            .limitRefreshPeriod(Duration.ofMinutes(1))
            .timeoutDuration(Duration.ofMillis(0))
            .build();

        return registry.rateLimiter("account-opening", accountConfig);
    }
}
