package com.helios.ledger.application.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.StringJoiner;

/**
 * A stable fingerprint of the *intent* behind a request.
 *
 * <p>Two requests with the same idempotency key are the same movement only if their fingerprint
 * matches; otherwise the key is being misused and the caller is told so instead of silently
 * receiving somebody else's receipt.
 */
public final class RequestFingerprint {

    private RequestFingerprint() {
    }

    public static String of(String operation, Object... parts) {
        StringJoiner joiner = new StringJoiner("|");
        joiner.add(operation);
        for (Object part : parts) {
            joiner.add(part == null ? "" : String.valueOf(part));
        }
        return sha256Hex(joiner.toString());
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the JLS", ex);
        }
    }
}
