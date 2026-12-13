package com.freddyold.fstaffcore.ranks;

/** A player's current rank, and when it expires - null means permanent. */
public record PlayerRankAssignment(String rankName, Long expiresAtMillis) {

    public boolean isExpired() {
        return expiresAtMillis != null && System.currentTimeMillis() >= expiresAtMillis;
    }

    public boolean isPermanent() {
        return expiresAtMillis == null;
    }
}
