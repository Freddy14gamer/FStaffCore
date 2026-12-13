package com.freddyold.fstaffcore.sanctions;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks muted players. expiry == null means a permanent mute; otherwise
 * it's a millis timestamp checked lazily on each chat attempt (no need for
 * a repeating task just to expire mutes).
 */
public class MuteManager {

    private final Map<UUID, Long> muted = new ConcurrentHashMap<>();
    private final Map<UUID, Long> tokens = new ConcurrentHashMap<>();
    private final java.util.concurrent.atomic.AtomicLong sequence = new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis());

    public long mute(UUID target, Long expiryMillisOrNull) {
        long token = sequence.incrementAndGet();
        restore(target, expiryMillisOrNull, token);
        return token;
    }

    public void restore(UUID target, Long expiryMillisOrNull, long token) {
        sequence.accumulateAndGet(token, Math::max);
        tokens.put(target, token);
        muted.put(target, expiryMillisOrNull == null ? -1L : expiryMillisOrNull);
    }

    public long token(UUID target) { return tokens.getOrDefault(target, 0L); }
    public Long expiry(UUID target) { return muted.get(target); }

    public void unmute(UUID target) {
        muted.remove(target);
        tokens.remove(target);
    }

    public boolean isMuted(UUID target) {
        Long expiry = muted.get(target);
        if (expiry == null) {
            return false;
        }
        if (expiry == -1L) {
            return true;
        }
        if (System.currentTimeMillis() >= expiry) {
            unmute(target);
            return false;
        }
        return true;
    }

    public boolean isPermanent(UUID target) {
        Long expiry = muted.get(target);
        return expiry != null && expiry == -1L;
    }

    /** Millis left on a temporary mute; 0 if permanent, not muted, or already expired. */
    public long remainingMillis(UUID target) {
        Long expiry = muted.get(target);
        if (expiry == null || expiry == -1L) {
            return 0;
        }
        return Math.max(0, expiry - System.currentTimeMillis());
    }
}
