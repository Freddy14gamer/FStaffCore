package com.freddyold.fstaffcore.sanctions;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import com.freddyold.fstaffcore.storage.HistoryEntry;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Owns in-progress sanction drafts (one per staff member mid-GUI-flow), the
 * queue of permanent bans awaiting a second staff member's approval, and
 * the direct command path (/fban, /ftempban, etc.) - which builds a
 * PendingSanction programmatically and routes it through the exact same
 * confirm()/apply() logic the GUI uses, so a command-issued ban gets the
 * same double-approval safety net, watch notifications, and logging as a
 * GUI-issued one, without a second implementation of any of that.
 */
public class SanctionManager {

    private final FStaffCore plugin;
    private final Map<UUID, PendingSanction> drafts = new ConcurrentHashMap<>();
    private final Map<String, PendingSanction> awaitingApproval = new ConcurrentHashMap<>();
    private final SanctionRevisionGuard revisions = new SanctionRevisionGuard();

    public void trackBanRuntimeChange(String kind, String key) {
        revisions.changed("BAN:" + kind + ":" + key.toLowerCase(java.util.Locale.ROOT));
    }

    private String liveKey(HistoryEntry entry) {
        return entry.kind() == HistoryEntry.Kind.BAN ? "BAN:" + entry.banKind() + ":" + entry.banKey().toLowerCase(java.util.Locale.ROOT)
                : "MUTE:" + entry.targetUuid();
    }

    public SanctionManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    public PendingSanction startDraft(Player staff, Player target) {
        return startDraft(staff, target, target.getName());
    }

    /** Crea un borrador tambien para jugadores desconectados. */
    public PendingSanction startDraft(Player staff, OfflinePlayer target, String targetName) {
        PendingSanction draft = new PendingSanction(staff.getUniqueId(), staff.getName(),
                target.getUniqueId(), targetName);
        drafts.put(staff.getUniqueId(), draft);
        return draft;
    }

    public PendingSanction getDraft(Player staff) {
        return drafts.get(staff.getUniqueId());
    }

    public void discardDraft(Player staff) {
        drafts.remove(staff.getUniqueId());
    }

    /** Resolves reason display text from config.yml's predefined-reasons list. */
    public List<Map<?, ?>> predefinedReasons() {
        return plugin.getConfig().getMapList("sanctions.predefined-reasons");
    }

    public List<String> predefinedDurations() {
        return plugin.getConfig().getStringList("sanctions.predefined-durations").stream()
                .filter(d -> !d.equalsIgnoreCase("permanent"))
                .filter(this::isValidConfiguredDuration)
                .toList();
    }

    private boolean isValidConfiguredDuration(String label) {
        try {
            parseDurationMillis(label);
            return true;
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Duracion ignorada en config.yml: " + label);
            return false;
        }
    }

    public long parseDurationMillis(String label) {
        if (label == null || !label.matches("[1-9][0-9]*[mhd]")) {
            throw new IllegalArgumentException("Duracion invalida: " + label);
        }
        String unit = label.substring(label.length() - 1);
        try {
            long amount = Long.parseLong(label.substring(0, label.length() - 1));
            return switch (unit) {
                case "h" -> Math.multiplyExact(Math.multiplyExact(amount, 60L * 60L), 1000L);
                case "d" -> Math.multiplyExact(Math.multiplyExact(amount, 24L * 60L * 60L), 1000L);
                case "m" -> Math.multiplyExact(amount, 60L * 1000L);
                default -> throw new IllegalArgumentException("Unidad invalida: " + unit);
            };
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException("Duracion fuera de rango: " + label, e);
        }
    }

    /**
     * Called when the staff member hits final confirm (GUI) or issues a
     * direct command. Permanent bans go through a second-staff approval
     * queue unless the config toggle is off OR the acting staff has
     * fstaffmode.sanciones.bypass-approval - meant for senior staff so the
     * safety net only slows down lower-ranked staff, as requested.
     */
    public void confirm(Player staff, PendingSanction draft) {
        if (!authorized(staff) || draft == null || !draft.staffUuid().equals(staff.getUniqueId())) return;
        if (draft.type() == null || draft.reasonInternal() == null || draft.reasonInternal().isBlank()
                || draft.reasonInternal().length() > 256 || draft.targetName() == null
                || (draft.needsDurationStep() && !draft.permanent()
                    && (draft.durationMillis() <= 0 || draft.durationMillis() > Long.MAX_VALUE - System.currentTimeMillis()))) {
            plugin.lang().send(staff, "sanctions.invalid-draft");
            return;
        }
        if (!draft.claimSubmission()) return;
        draft = draft.snapshot();
        boolean needsSecondApproval = draft.type() == SanctionType.BAN
                && draft.permanent()
                && plugin.getConfig().getBoolean("sanctions.double-confirm-permaban", true)
                && !staff.hasPermission("fstaffmode.sanciones.bypass-approval");

        drafts.remove(staff.getUniqueId());

        if (needsSecondApproval) {
            String id = generateShortId();
            awaitingApproval.put(id, draft);
            plugin.lang().send(staff, "sanctions.pending-approval-sent", "id", id);
            notifyOtherStaffForApproval(staff, draft, id);
            return;
        }

        apply(draft);
    }

    public void approve(Player approver, String id) {
        if (!authorized(approver)) return;
        PendingSanction draft = awaitingApproval.get(id);
        if (draft == null) {
            plugin.lang().send(approver, "sanctions.approval-not-found");
            return;
        }
        if (draft.staffUuid().equals(approver.getUniqueId())) {
            plugin.lang().send(approver, "sanctions.approval-self-not-allowed");
            return;
        }
        if (!awaitingApproval.remove(id, draft)) return;
        apply(draft);
        plugin.lang().send(approver, "sanctions.approval-applied");
    }

    private void notifyOtherStaffForApproval(Player requester, PendingSanction draft, String id) {
        for (UUID uuid : plugin.staffMode().getActiveSessions().keySet()) {
            Player staff = plugin.getServer().getPlayer(uuid);
            if (staff == null || staff.equals(requester) || !staff.hasPermission("fstaffmode.sanciones")) {
                continue;
            }
            plugin.lang().send(staff, "sanctions.pending-approval-notice",
                    "staff", requester.getName(), "player", draft.targetName(),
                    "id", id, "reason", draft.reasonPublic() == null ? "-" : draft.reasonPublic());
        }
    }

    // ---- Direct command path: builds a draft and reuses confirm()/apply() ----

    public void directKick(Player staff, Player target, String reason, boolean announce) {
        PendingSanction draft = new PendingSanction(staff.getUniqueId(), staff.getName(), target.getUniqueId(), target.getName());
        draft.type(SanctionType.KICK);
        draft.reason(reason, "Sancionado");
        draft.announce(announce);
        confirm(staff, draft);
    }

    public void directMute(Player staff, OfflinePlayer target, String targetName, Long durationMillis, String reason, boolean announce) {
        PendingSanction draft = new PendingSanction(staff.getUniqueId(), staff.getName(), target.getUniqueId(), targetName);
        draft.type(SanctionType.MUTE);
        draft.permanent(durationMillis == null);
        if (durationMillis != null) {
            draft.duration(formatMillisAsLabel(durationMillis), durationMillis);
        }
        draft.reason(reason, "Sancionado");
        draft.announce(announce);
        confirm(staff, draft);
    }

    public void directBan(Player staff, OfflinePlayer target, String targetName, Long durationMillis, String reason, boolean announce) {
        PendingSanction draft = new PendingSanction(staff.getUniqueId(), staff.getName(), target.getUniqueId(), targetName);
        draft.type(SanctionType.BAN);
        draft.permanent(durationMillis == null);
        if (durationMillis != null) {
            draft.duration(formatMillisAsLabel(durationMillis), durationMillis);
        }
        draft.reason(reason, "Sancionado");
        draft.announce(announce);
        confirm(staff, draft);
    }

    /** IP bans require the target to be online at the moment of banning, to capture a real address. */
    public boolean directBanIp(Player staff, Player target, Long durationMillis, String reason, boolean announce) {
        var address = target.getAddress();
        if (address == null || address.getAddress() == null) {
            return false;
        }
        PendingSanction draft = new PendingSanction(staff.getUniqueId(), staff.getName(), target.getUniqueId(), target.getName());
        draft.type(SanctionType.BAN);
        draft.permanent(durationMillis == null);
        if (durationMillis != null) {
            draft.duration(formatMillisAsLabel(durationMillis), durationMillis);
        }
        draft.reason(reason, "Sancionado");
        draft.announce(announce);
        draft.ipAddress(address.getAddress().getHostAddress());
        confirm(staff, draft);
        return true;
    }

    public boolean unban(Player staff, String targetName, String reason) {
        if (!authorized(staff) || reason == null || reason.isBlank() || reason.length() > 256) return false;
        BanList nameBans = Bukkit.getBanList(BanList.Type.NAME);
        if (!nameBans.isBanned(targetName)) {
            plugin.lang().send(staff, "sanctions.unban-not-active", "player", targetName);
            return false;
        }
        nameBans.pardon(targetName);
        trackBanRuntimeChange("NAME", targetName);
        plugin.lang().send(staff, "sanctions.unban-applied", "player", targetName);
        plugin.storage().logAction(staff.getUniqueId().toString(), null, "UNBAN", targetName + ": " + reason);
        var target = Bukkit.getOfflinePlayer(targetName);
        plugin.storage().markBanLifted(target.getUniqueId().toString(), targetName, staff.getName(), reason);
        return true;
    }

    public boolean unmute(Player staff, OfflinePlayer target, String targetName, String reason) {
        if (!authorized(staff) || reason == null || reason.isBlank() || reason.length() > 256) return false;
        if (!plugin.mute().isMuted(target.getUniqueId())) {
            plugin.lang().send(staff, "sanctions.unmute-not-active", "player", targetName);
            return false;
        }
        plugin.mute().unmute(target.getUniqueId());
        revisions.changed("MUTE:" + target.getUniqueId());
        plugin.lang().send(staff, "sanctions.unmute-applied", "player", targetName);
        plugin.storage().logAction(staff.getUniqueId().toString(), target.getUniqueId().toString(), "UNMUTE", reason);
        plugin.storage().markMuteLifted(target.getUniqueId().toString(), staff.getName(), reason);
        return true;
    }

    private String formatMillisAsLabel(long millis) {
        long minutes = millis / 60000;
        if (minutes % (60L * 24) == 0) {
            return (minutes / (60 * 24)) + "d";
        }
        if (minutes % 60 == 0) {
            return (minutes / 60) + "h";
        }
        return minutes + "m";
    }

    // ---- Applying the sanction for real ----

    static String publicReason(PendingSanction sanction) {
        String visible = sanction.reasonPublic();
        return visible == null || visible.isBlank() ? "FStaffCore" : visible;
    }

    private void apply(PendingSanction sanction) {
        OfflinePlayer target = Bukkit.getOfflinePlayer(sanction.targetUuid());
        String targetName = sanction.targetName();
        String visible = publicReason(sanction);

        switch (sanction.type()) {
            case KICK -> {
                Player online = target.getPlayer();
                if (online != null) {
                    online.kick(plugin.lang().component(online, "suite.kick-message", "reason", visible));
                }
            }
            case MUTE -> {
                Long expiry = sanction.permanent() ? null : System.currentTimeMillis() + sanction.durationMillis();
                long token = plugin.mute().mute(sanction.targetUuid(), expiry);
                revisions.changed("MUTE:" + sanction.targetUuid());
                plugin.storage().logTrackedSanction(false, sanction.targetUuid().toString(), targetName,
                        sanction.staffUuid().toString(), sanction.staffName(), sanction.reasonInternal(),
                        sanction.permanent() ? null : sanction.durationLabel(), null, null, token, expiry == null ? 0 : expiry, null);
            }
            case BAN -> {
                Date expiry = sanction.permanent() ? null : new Date((System.currentTimeMillis() + sanction.durationMillis()) / 1000 * 1000);
                String runtimeSource = "FStaffCore:" + UUID.randomUUID();
                if (sanction.isIpBan()) {
                    Bukkit.getBanList(BanList.Type.IP).addBan(sanction.ipAddress(), visible, expiry, runtimeSource);
                } else {
                    Bukkit.getBanList(BanList.Type.NAME).addBan(targetName, visible, expiry, runtimeSource);
                }
                Player online = target.getPlayer();
                if (online != null) {
                    online.kick(plugin.lang().component(online, "suite.ban-message", "reason", visible));
                }
                String banKey = sanction.isIpBan() ? sanction.ipAddress() : targetName;
                trackBanRuntimeChange(sanction.isIpBan() ? "IP" : "NAME", banKey);
                var entry = Bukkit.getBanList(sanction.isIpBan() ? BanList.Type.IP : BanList.Type.NAME).getBanEntry(banKey);
                plugin.storage().logTrackedSanction(true, sanction.targetUuid().toString(), targetName,
                        sanction.staffUuid().toString(), sanction.staffName(), sanction.reasonInternal(),
                        sanction.permanent() ? null : sanction.durationLabel(), sanction.isIpBan() ? "IP" : "NAME", banKey.toLowerCase(java.util.Locale.ROOT),
                        entry != null && entry.getCreated() != null ? entry.getCreated().getTime() / 1000 * 1000 : 0,
                        entry != null && entry.getExpiration() != null ? entry.getExpiration().getTime() : 0, runtimeSource, visible);
            }
        }

        plugin.storage().logAction(sanction.staffUuid().toString(), sanction.targetUuid().toString(),
                "SANCTION_" + sanction.type(), sanction.reasonInternal());
        plugin.watch().notify(sanction.staffUuid(), "aplicó " + sanction.type() + " a " + targetName);

        Player staffPlayer = Bukkit.getPlayer(sanction.staffUuid());
        if (staffPlayer != null) {
            plugin.lang().send(staffPlayer, "sanctions.staff-applied", "player", targetName,
                    "type", sanction.type().name(), "duration", sanction.permanent() ? "∞" : java.util.Objects.toString(sanction.durationLabel(), "-"),
                    "reason", sanction.reasonInternal(), "visibility", visibility(staffPlayer, sanction));
        }

        if (sanction.announce()) {
            announce(sanction, targetName);
        }
        if (plugin.getConfig().getBoolean("sanctions.staff-notifications", true)) {
            for (Player recipient : plugin.getServer().getOnlinePlayers()) {
                if (recipient == staffPlayer || !StaffAuthorization.canView(recipient, "fstaffmode.logs")
                        || !StaffAuthorization.canView(recipient, "fstaffmode.sanciones")) continue;
                plugin.lang().send(recipient, "sanctions.staff-notice", "player", targetName, "type", sanction.type().name(),
                        "reason", sanction.reasonInternal(), "duration", sanction.permanent() ? "∞" : java.util.Objects.toString(sanction.durationLabel(), "-"),
                        "visibility", visibility(recipient, sanction));
            }
        }
    }

    /**
     * Picks a random line from a rotating pool of announcement phrasings
     * instead of always the exact same sentence - still dignified/serious
     * in tone (sanctions affect real people), just not robotically
     * identical every single time.
     */
    private void announce(PendingSanction sanction, String targetName) {
        String key = switch (sanction.type()) {
            case KICK -> "sanctions.public-kick";
            case MUTE -> sanction.permanent() ? "sanctions.public-mute-perm" : "sanctions.public-mute-temp";
            case BAN -> sanction.permanent() ? "sanctions.public-permaban" : "sanctions.public-tempban";
        };
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            String legacy = key.replace(".public-", ".announce-");
            String selected = !plugin.lang().hasCustomText(online, key) && plugin.lang().hasCustomText(online, legacy) ? legacy : key;
            plugin.lang().send(online, selected, "player", targetName,
                    "reason", publicReason(sanction), "duration", sanction.durationLabel() == null ? "" : sanction.durationLabel());
        }
    }

    private String visibility(Player viewer, PendingSanction sanction) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(
                plugin.lang().component(viewer, sanction.announce() ? "sanctions.visibility-public" : "sanctions.visibility-silent"));
    }

    private boolean authorized(Player staff) {
        if (StaffAuthorization.canExecute(staff, "fstaffmode.sanciones")) return true;
        if (staff != null && staff.isOnline()) plugin.lang().send(staff, "general.no-permission");
        return false;
    }

    public boolean matchesLive(HistoryEntry entry) {
        if (!entry.editable()) return false;
        if (entry.kind() == HistoryEntry.Kind.MUTE) {
            UUID uuid = UUID.fromString(entry.targetUuid());
            return plugin.mute().isMuted(uuid) && plugin.mute().token(uuid) == entry.runtimeCreated();
        }
        if (!"NAME".equals(entry.banKind()) && !"IP".equals(entry.banKind())) return false;
        BanList list = Bukkit.getBanList("IP".equals(entry.banKind()) ? BanList.Type.IP : BanList.Type.NAME);
        org.bukkit.BanEntry live = list.getBanEntry(entry.banKey());
        return list.isBanned(entry.banKey()) && RuntimeBanIdentity.matches(entry, live);
    }

    /** La vista antigua nunca decide que sancion se quita. */
    public void changeFromHistory(Player staff, HistoryEntry selected, String reason, boolean revoke,
                                  java.util.function.Consumer<Boolean> finished) {
        if (!canManageHistory(staff) || selected == null || !selected.editable()
                || reason == null || reason.isBlank() || reason.length() > 256) {
            finished.accept(false); return;
        }
        String key = liveKey(selected);
        var watch = revisions.watch(key);
        plugin.storage().queryCurrentHistoryEntry(selected, current -> {
            if (!canManageHistory(staff) || current == null || !current.equals(selected)
                    || !watch.unchanged() || !matchesLive(current)) {
                watch.close();
                plugin.lang().send(staff, "history.stale");
                finished.accept(false); return;
            }
            UUID target = UUID.fromString(current.targetUuid());
            BanList bans = current.kind() == HistoryEntry.Kind.BAN
                    ? Bukkit.getBanList("IP".equals(current.banKind()) ? BanList.Type.IP : BanList.Type.NAME) : null;
            Long muteExpiry = bans == null ? plugin.mute().expiry(target) : null;
            try {
                if (revoke) {
                    if (bans != null) bans.pardon(current.banKey());
                    else plugin.mute().unmute(target);
                }
            } catch (RuntimeException error) {
                watch.close();
                plugin.getLogger().log(java.util.logging.Level.WARNING, "No se pudo cambiar la sancion.", error);
                finished.accept(false); return;
            }
            revisions.changed(key);
            watch.checkpoint();
            plugin.storage().changeHistoryEntry(current, staff.getUniqueId().toString(), staff.getName(), reason, revoke, saved -> {
                try {
                    if (!saved && watch.unchanged()) {
                        // Si falla el guardado, no dejamos una sancion quitada sin registro.
                        if (revoke && bans != null && bans.getBanEntry(current.banKey()) == null) {
                            var restored = bans.addBan(current.banKey(), current.liveReason(),
                                    current.expiresAt() == 0 ? null : new Date(current.expiresAt()), current.runtimeSource());
                            restored.setCreated(new Date(current.runtimeCreated())); restored.save();
                        } else if (revoke && bans == null && !plugin.mute().isMuted(target)) {
                            plugin.mute().restore(target, muteExpiry == null || muteExpiry == -1 ? null : muteExpiry, current.runtimeCreated());
                        }
                    }
                    if (staff.isOnline()) plugin.lang().send(staff, saved ? "history.saved" : "history.failed");
                    finished.accept(saved);
                } finally { watch.close(); }
            });
        });
    }

    private boolean canManageHistory(Player staff) {
        return StaffAuthorization.canExecute(staff, "fstaffmode.sanciones")
                && StaffAuthorization.canView(staff, "fstaffmode.logs")
                && StaffAuthorization.canExecute(staff, "fstaffmode.history.manage")
                && plugin.getConfig().getBoolean("gui.history.allow-management", true);
    }

    private String generateShortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
