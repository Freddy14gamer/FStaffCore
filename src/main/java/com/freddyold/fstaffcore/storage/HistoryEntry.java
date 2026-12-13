package com.freddyold.fstaffcore.storage;

/** Cada entrada conserva su identidad aunque cambien los filtros del menu. */
public record HistoryEntry(long id, Kind kind, String targetUuid, String targetName,
                           String staffName, String reason, String duration, long createdAt,
                           boolean active, String liftedBy, String liftReason, long liftedAt,
                           String banKind, String banKey, long runtimeCreated, long expiresAt, String runtimeSource,
                           String runtimeReason) {
    // Compatible con registros anteriores a 1.1 y con los constructores de otras integraciones.
    public HistoryEntry(long id, Kind kind, String targetUuid, String targetName, String staffName,
                        String reason, String duration, long createdAt, boolean active, String liftedBy,
                        String liftReason, long liftedAt, String banKind, String banKey, long runtimeCreated,
                        long expiresAt, String runtimeSource) {
        this(id, kind, targetUuid, targetName, staffName, reason, duration, createdAt, active,
                liftedBy, liftReason, liftedAt, banKind, banKey, runtimeCreated, expiresAt, runtimeSource, null);
    }

    public String liveReason() { return runtimeReason == null ? reason : runtimeReason; }

    public enum Kind { BAN, MUTE, KICK, NOTE }

    public boolean editable() {
        return active && (kind == Kind.MUTE || kind == Kind.BAN)
                && runtimeCreated > 0 && (kind != Kind.BAN || banKind != null && banKey != null && runtimeSource != null);
    }
}
