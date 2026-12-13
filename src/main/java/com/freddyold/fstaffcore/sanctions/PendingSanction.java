package com.freddyold.fstaffcore.sanctions;

import java.util.UUID;

/**
 * Mutable draft of a sanction as the staff member walks through the GUI:
 * type -> duration (ban/mute only) -> reason -> announce -> confirm.
 * One instance per staff member while they have the GUI open.
 */
public class PendingSanction {

    private final UUID staffUuid;
    private final String staffName;
    private final UUID targetUuid;
    private final String targetName;

    private SanctionType type;
    private boolean permanent;
    private String durationLabel;
    private long durationMillis;
    private String reasonInternal;
    private String reasonPublic;
    private boolean announce;
    private String ipAddress;
    private boolean submitted;

    public synchronized boolean claimSubmission() {
        if (submitted) return false;
        submitted = true;
        return true;
    }

    public PendingSanction snapshot() {
        PendingSanction copy = new PendingSanction(staffUuid, staffName, targetUuid, targetName);
        copy.type = type; copy.permanent = permanent; copy.durationLabel = durationLabel;
        copy.durationMillis = durationMillis; copy.reasonInternal = reasonInternal;
        copy.reasonPublic = reasonPublic; copy.announce = announce; copy.ipAddress = ipAddress;
        return copy;
    }

    public PendingSanction(UUID staffUuid, String staffName, UUID targetUuid, String targetName) {
        this.staffUuid = staffUuid;
        this.staffName = staffName;
        this.targetUuid = targetUuid;
        this.targetName = targetName;
    }

    public UUID staffUuid() {
        return staffUuid;
    }

    public String staffName() {
        return staffName;
    }

    public UUID targetUuid() {
        return targetUuid;
    }

    public String targetName() {
        return targetName;
    }

    public SanctionType type() {
        return type;
    }

    public void type(SanctionType type) {
        this.type = type;
    }

    public boolean permanent() {
        return permanent;
    }

    public void permanent(boolean permanent) {
        this.permanent = permanent;
    }

    public String durationLabel() {
        return durationLabel;
    }

    public long durationMillis() {
        return durationMillis;
    }

    public void duration(String label, long millis) {
        this.durationLabel = label;
        this.durationMillis = millis;
    }

    public String reasonInternal() {
        return reasonInternal;
    }

    public String reasonPublic() {
        return reasonPublic;
    }

    public void reason(String internal, String publicText) {
        this.reasonInternal = internal;
        this.reasonPublic = publicText;
    }

    public boolean announce() {
        return announce;
    }

    public void announce(boolean announce) {
        this.announce = announce;
    }

    public String ipAddress() {
        return ipAddress;
    }

    /** Set when this ban should target a connection (IP) instead of an account name. */
    public void ipAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public boolean isIpBan() {
        return ipAddress != null;
    }

    /** Ban and mute need a duration step; kick goes straight to reason. */
    public boolean needsDurationStep() {
        return type == SanctionType.BAN || type == SanctionType.MUTE;
    }
}
