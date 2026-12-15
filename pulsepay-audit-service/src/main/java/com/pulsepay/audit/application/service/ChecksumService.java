package com.pulsepay.audit.application.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Service for calculating and verifying SHA-256 checksums used in tamper detection.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
public class ChecksumService {

    private static final String SHA_256 = "SHA-256";

    /**
     * Calculates a SHA-256 checksum of the concatenation of all provided parts.
     * Null parts are treated as empty strings.
     *
     * @param parts the string parts to concatenate before hashing
     * @return lowercase hex-encoded SHA-256 digest (64 characters)
     */
    public String calculateChecksum(String... parts) {
        try {
            MessageDigest digest = MessageDigest.getInstance(SHA_256);
            StringBuilder combined = new StringBuilder();
            for (String part : parts) {
                combined.append(part != null ? part : "");
            }
            byte[] hash = digest.digest(combined.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is mandated by the JVM spec — this should never happen
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Verifies that the provided checksum matches a freshly calculated SHA-256
     * of the given parts.
     *
     * @param checksum the expected checksum (hex string)
     * @param parts    the string parts to hash
     * @return true if the stored checksum equals the recalculated one
     */
    public boolean verifyChecksum(String checksum, String... parts) {
        if (checksum == null || checksum.isBlank()) {
            log.warn("Checksum verification attempted with blank stored checksum");
            return false;
        }
        String calculated = calculateChecksum(parts);
        boolean valid = calculated.equalsIgnoreCase(checksum);
        if (!valid) {
            log.warn("Checksum mismatch — potential tamper detected. Expected: {}, Got: {}",
                    checksum, calculated);
        }
        return valid;
    }
}
