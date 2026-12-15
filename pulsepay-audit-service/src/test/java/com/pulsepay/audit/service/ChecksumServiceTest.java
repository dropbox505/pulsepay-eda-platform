package com.pulsepay.audit.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pulsepay.audit.service.ChecksumService;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for ChecksumService.
 * No Spring context needed — ChecksumService has no dependencies.
 */
@ExtendWith(MockitoExtension.class)
class ChecksumServiceTest {

    private final ChecksumService checksumService = new ChecksumService();

    // -------------------------------------------------------------------------
    // calculateChecksum tests
    // -------------------------------------------------------------------------

    @Test
    void calculateChecksum_sameInputs_returnsSameHash() {
        String hash1 = checksumService.calculateChecksum("part1", "part2", "part3");
        String hash2 = checksumService.calculateChecksum("part1", "part2", "part3");

        assertThat(hash1).isEqualTo(hash2);
    }

    @Test
    void calculateChecksum_differentInputs_returnsDifferentHash() {
        String hash1 = checksumService.calculateChecksum("part1", "part2");
        String hash2 = checksumService.calculateChecksum("part1", "partX");

        assertThat(hash1).isNotEqualTo(hash2);
    }

    @Test
    void calculateChecksum_nullPartTreatedAsEmpty_sameAsEmptyString() {
        // null part and "" should contribute identical bytes to the concatenation
        String hashWithNull  = checksumService.calculateChecksum("a", null, "b");
        String hashWithEmpty = checksumService.calculateChecksum("a", "", "b");

        assertThat(hashWithNull).isEqualTo(hashWithEmpty);
    }

    @Test
    void calculateChecksum_returnsValidSHA256_64HexChars() {
        String hash = checksumService.calculateChecksum("some", "data");

        // SHA-256 produces a 32-byte digest → 64 hex characters
        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[0-9a-f]{64}");
    }

    @Test
    void calculateChecksum_singlePart_returnsValidHash() {
        String hash = checksumService.calculateChecksum("single-value");

        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[0-9a-f]{64}");
    }

    @Test
    void calculateChecksum_emptyParts_returnsHashOfEmptyString() {
        String hash1 = checksumService.calculateChecksum();
        String hash2 = checksumService.calculateChecksum("");

        // Both result in a hash of an empty string
        assertThat(hash1).isEqualTo(hash2);
    }

    @Test
    void calculateChecksum_orderMatters_differentOrderGivesDifferentHash() {
        String hash1 = checksumService.calculateChecksum("aaa", "bbb");
        String hash2 = checksumService.calculateChecksum("bbb", "aaa");

        assertThat(hash1).isNotEqualTo(hash2);
    }

    // -------------------------------------------------------------------------
    // verifyChecksum tests
    // -------------------------------------------------------------------------

    @Test
    void verifyChecksum_valid_calculatedMatchesStored_returnsTrue() {
        String[] parts = {"auditId-1", "AccountCreated", "account-123", "{}", "2024-01-01T00:00:00"};
        String stored = checksumService.calculateChecksum(parts);

        boolean result = checksumService.verifyChecksum(stored, parts);

        assertThat(result).isTrue();
    }

    @Test
    void verifyChecksum_tampered_differentParts_returnsFalse() {
        String stored = checksumService.calculateChecksum("auditId-1", "AccountCreated");

        // Different parts → different hash
        boolean result = checksumService.verifyChecksum(stored, "auditId-1", "AccountDeleted");

        assertThat(result).isFalse();
    }

    @Test
    void verifyChecksum_caseInsensitiveComparison_returnsTrue() {
        String lowerCaseHash = checksumService.calculateChecksum("test-data");
        // Stored hash in UPPER case should still match
        boolean result = checksumService.verifyChecksum(lowerCaseHash.toUpperCase(), "test-data");

        assertThat(result).isTrue();
    }

    @Test
    void verifyChecksum_blankChecksum_returnsFalse() {
        boolean result = checksumService.verifyChecksum("   ", "some", "data");

        assertThat(result).isFalse();
    }

    @Test
    void verifyChecksum_emptyChecksum_returnsFalse() {
        boolean result = checksumService.verifyChecksum("", "some", "data");

        assertThat(result).isFalse();
    }

    @Test
    void verifyChecksum_nullChecksum_returnsFalse() {
        boolean result = checksumService.verifyChecksum(null, "some", "data");

        assertThat(result).isFalse();
    }

    @Test
    void verifyChecksum_wrongHash_returnsFalse() {
        boolean result = checksumService.verifyChecksum(
                "0000000000000000000000000000000000000000000000000000000000000000",
                "some", "data");

        assertThat(result).isFalse();
    }

    // -------------------------------------------------------------------------
    // calculateChecksum — additional edge cases
    // -------------------------------------------------------------------------

    @Test
    void calculateChecksum_manyParts_returnsValidHash() {
        String hash = checksumService.calculateChecksum(
                "part1", "part2", "part3", "part4", "part5",
                "part6", "part7", "part8", "part9", "part10");

        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[0-9a-f]{64}");
    }

    @Test
    void calculateChecksum_unicodeChars_returnsValidHash() {
        String hash = checksumService.calculateChecksum("你好", "مرحبا", "こんにちは");

        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[0-9a-f]{64}");
    }

    @Test
    void calculateChecksum_specialChars_returnsValidHash() {
        String hash = checksumService.calculateChecksum("!@#$%^&*()");

        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[0-9a-f]{64}");
    }

    @Test
    void calculateChecksum_whitespaceInputs_eachProducesDifferentHash() {
        String hashSpace   = checksumService.calculateChecksum(" ");
        String hashTab     = checksumService.calculateChecksum("\t");
        String hashNewline = checksumService.calculateChecksum("\n");

        assertThat(hashSpace).isNotEqualTo(hashTab);
        assertThat(hashSpace).isNotEqualTo(hashNewline);
        assertThat(hashTab).isNotEqualTo(hashNewline);
    }

    // -------------------------------------------------------------------------
    // verifyChecksum — part-count and ordering tests
    // -------------------------------------------------------------------------

    @Test
    void verifyChecksum_wrongPartOrder_returnsFalse() {
        String stored = checksumService.calculateChecksum("alpha", "beta", "gamma");

        boolean result = checksumService.verifyChecksum(stored, "gamma", "beta", "alpha");

        assertThat(result).isFalse();
    }

    @Test
    void verifyChecksum_extraPart_returnsFalse() {
        String stored = checksumService.calculateChecksum("part1", "part2");

        boolean result = checksumService.verifyChecksum(stored, "part1", "part2", "extra");

        assertThat(result).isFalse();
    }

    @Test
    void verifyChecksum_missingPart_returnsFalse() {
        String stored = checksumService.calculateChecksum("part1", "part2", "part3");

        boolean result = checksumService.verifyChecksum(stored, "part1", "part2");

        assertThat(result).isFalse();
    }
}
