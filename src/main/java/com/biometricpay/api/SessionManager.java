package com.biometricpay.api;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory, thread-safe opaque session token manager for the educational REST API.
 *
 * <p>Tokens are generated with {@link SecureRandom} (256 bits) and URL-safe Base64 encoded.
 * Sessions expire automatically after 30 minutes and are revoked on logout.
 * Note: In-memory sessions are cleared when the API server restarts.</p>
 */
public class SessionManager {

    private static final int TOKEN_BYTES = 32;
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(30);

    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, SessionInfo> sessions = new ConcurrentHashMap<>();
    private final Duration sessionTtl;

    public SessionManager() {
        this(DEFAULT_TTL);
    }

    public SessionManager(Duration sessionTtl) {
        if (sessionTtl == null || sessionTtl.isNegative() || sessionTtl.isZero()) {
            throw new IllegalArgumentException("Session TTL must be positive.");
        }
        this.sessionTtl = sessionTtl;
    }

    /**
     * Creates a new opaque session token bound to the authenticated user ID.
     */
    public SessionInfo createSession(int userId) {
        pruneExpired();
        byte[] raw = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        Instant now = Instant.now();
        Instant expiresAt = now.plus(sessionTtl);
        SessionInfo info = new SessionInfo(token, userId, now, expiresAt);
        sessions.put(token, info);
        return info;
    }

    /**
     * Validates the provided opaque Bearer token and returns the authenticated user ID,
     * or {@code null} if missing, unknown, or expired.
     */
    public Integer validateAndGetUserId(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        SessionInfo info = sessions.get(token);
        if (info == null) {
            return null;
        }
        if (Instant.now().isAfter(info.expiresAt())) {
            sessions.remove(token, info);
            return null;
        }
        return info.userId();
    }

    /**
     * Revokes the specified session token immediately (logout).
     */
    public boolean revokeSession(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        return sessions.remove(token) != null;
    }

    private void pruneExpired() {
        Instant now = Instant.now();
        sessions.entrySet().removeIf(entry -> now.isAfter(entry.getValue().expiresAt()));
    }

    public record SessionInfo(String token, int userId, Instant createdAt, Instant expiresAt) {
    }
}
