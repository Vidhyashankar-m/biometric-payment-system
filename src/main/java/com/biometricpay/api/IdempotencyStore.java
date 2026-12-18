package com.biometricpay.api;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory duplicate-payment protection store keyed by {@code userId:idempotencyKey}.
 *
 * <p>Prevents accidental double-clicks or concurrent duplicate HTTP submissions from
 * executing the same payment twice. Completed responses are cached for replay within
 * the TTL window.</p>
 *
 * <p><b>Limitation:</b> Because the existing MySQL schema has no idempotency column,
 * this store lives in JVM memory and does not survive server restarts. Database-level
 * row locking ({@code SELECT ... FOR UPDATE}) remains the primary safeguard against
 * concurrent overdrafts.</p>
 */
public class IdempotencyStore {

    private static final Duration DEFAULT_TTL = Duration.ofHours(2);

    private final Map<String, RecordEntry> entries = new ConcurrentHashMap<>();
    private final Duration ttl;

    public IdempotencyStore() {
        this(DEFAULT_TTL);
    }

    public IdempotencyStore(Duration ttl) {
        this.ttl = ttl;
    }

    /**
     * Attempts to reserve a key for the given user.
     *
     * @return {@link ReservationResult} indicating whether this request owns execution,
     *         must wait/reject because an identical request is in progress, or can replay
     *         a previously completed response.
     */
    public ReservationResult tryReserve(int userId, String key) {
        pruneExpired();
        String compositeKey = composeKey(userId, key);
        RecordEntry pending = RecordEntry.inProgress(Instant.now().plus(ttl));
        RecordEntry existing = entries.putIfAbsent(compositeKey, pending);

        if (existing == null) {
            return ReservationResult.acquired();
        }
        if (Instant.now().isAfter(existing.expiresAt())) {
            if (entries.replace(compositeKey, existing, pending)) {
                return ReservationResult.acquired();
            }
            existing = entries.get(compositeKey);
        }
        if (existing == null) {
            return tryReserve(userId, key);
        }
        if (!existing.completed()) {
            return ReservationResult.inProgress();
        }
        return ReservationResult.replay(existing.statusCode(), existing.jsonBody());
    }

    /**
     * Marks a reserved key as completed with the exact HTTP status code and JSON body
     * so repeated submissions return the original result.
     */
    public void complete(int userId, String key, int statusCode, String jsonBody) {
        entries.put(composeKey(userId, key),
                new RecordEntry(true, statusCode, jsonBody, Instant.now().plus(ttl)));
    }

    /**
     * Releases a reservation when a request fails before payment execution (for example,
     * due to malformed JSON validation or transient error where retry is safe).
     */
    public void release(int userId, String key) {
        entries.remove(composeKey(userId, key));
    }

    private String composeKey(int userId, String key) {
        return userId + ":" + key.trim();
    }

    private void pruneExpired() {
        Instant now = Instant.now();
        entries.entrySet().removeIf(entry -> now.isAfter(entry.getValue().expiresAt()));
    }

    public enum Status {
        ACQUIRED,
        IN_PROGRESS,
        REPLAY
    }

    public record ReservationResult(Status status, int replayStatusCode, String replayJsonBody) {
        static ReservationResult acquired() {
            return new ReservationResult(Status.ACQUIRED, 0, null);
        }

        static ReservationResult inProgress() {
            return new ReservationResult(Status.IN_PROGRESS, 0, null);
        }

        static ReservationResult replay(int statusCode, String jsonBody) {
            return new ReservationResult(Status.REPLAY, statusCode, jsonBody);
        }
    }

    private record RecordEntry(boolean completed, int statusCode, String jsonBody, Instant expiresAt) {
        static RecordEntry inProgress(Instant expiresAt) {
            return new RecordEntry(false, 0, null, expiresAt);
        }
    }
}
