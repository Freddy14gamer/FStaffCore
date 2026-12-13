package com.freddyold.fstaffcore.easteregg;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Evita consultar la base por cada mensaje repetido; se usa en el hilo principal. */
final class EasterEggThrottle {
    private final Map<UUID, Long> lastAttempt = new HashMap<>();
    private static final long GAP = 2_000_000_000L;

    boolean accept(UUID player, long now) {
        Long previous = lastAttempt.get(player);
        if (previous != null && now - previous < GAP) return false;
        lastAttempt.put(player, now);
        return true;
    }

    void forget(UUID player) {
        lastAttempt.remove(player);
    }
}
