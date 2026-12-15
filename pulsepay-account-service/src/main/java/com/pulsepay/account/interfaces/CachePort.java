package com.pulsepay.account.interfaces;

import java.util.Optional;

import com.pulsepay.account.dto.AccountResponse;

public interface CachePort {

    /**
     * Caches an account response with 1-hour TTL.
     *
     * @param accountId the account ID as cache key
     * @param account   the account response to cache
     */
    void cacheAccount(String accountId, AccountResponse account);

    /**
     * Retrieves a cached account response.
     *
     * @param accountId the account ID
     * @return optional account response from cache
     */
    Optional<AccountResponse> getAccountFromCache(String accountId);

    /**
     * Evicts an account from the cache.
     *
     * @param accountId the account ID to evict
     */
    void evictAccount(String accountId);

    /**
     * Checks if an event has already been processed (for idempotency).
     *
     * @param eventId the event ID
     * @return true if event was already processed
     */
    boolean isEventProcessed(String eventId);

    /**
     * Marks an event as processed with 24-hour TTL.
     *
     * @param eventId the event ID to mark as processed
     */
    void markEventProcessed(String eventId);

    /**
     * Stores a value with a specified TTL in seconds.
     *
     * @param key   the cache key
     * @param value the value to store
     * @param ttlSeconds time to live in seconds
     */
    void put(String key, String value, long ttlSeconds);

    /**
     * Retrieves a value from cache.
     *
     * @param key the cache key
     * @return optional string value
     */
    Optional<String> get(String key);

    /**
     * Deletes a cache entry.
     *
     * @param key the cache key
     */
    void delete(String key);
}
