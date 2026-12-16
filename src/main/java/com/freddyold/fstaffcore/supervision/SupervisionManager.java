package com.freddyold.fstaffcore.supervision;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.StorageManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Turns the raw numbers StorageManager queries into readable messages for
 * /fs staffstats and /fs staffstats (ranking). Kept separate from
 * StorageManager on purpose: that class only knows SQL, this one only
 * knows "what does a staff member's activity look like to an admin".
 */
public class SupervisionManager {

    private final FStaffCore plugin;

    public SupervisionManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    public void sendStaffSummary(Player requester, UUID targetUuid) {
        String targetName = resolveName(targetUuid);
        plugin.storage().queryStaffSummary(targetUuid.toString(), summary -> {
            send(requester, "player-title", "player", targetName);

            if (summary.totalSessions() == 0 && summary.actionsByType().isEmpty()) {
                send(requester, "no-activity");
                return;
            }

            send(requester, "sessions", "count", String.valueOf(summary.totalSessions()));
            send(requester, "elapsed", "duration", formatDuration(summary.totalDurationMillis()));

            if (summary.actionsByType().isEmpty()) {
                return;
            }
            send(requester, "actions-label");
            summary.actionsByType().forEach((type, count) ->
                    send(requester, "action-row", "type", type, "count", String.valueOf(count)));
        });
    }

    public void sendRanking(Player requester) {
        plugin.storage().queryRanking(10, rows -> {
            if (rows.isEmpty()) {
                send(requester, "no-ranking");
                return;
            }
            send(requester, "ranking-title");
            int position = 1;
            for (StorageManager.RankingRow row : rows) {
                String name = resolveName(UUID.fromString(row.staffUuid()));
                send(requester, "ranking-row", "index", String.valueOf(position), "player", name, "count", String.valueOf(row.actionCount()));
                position++;
            }
        });
    }

    /**
     * The abuse-of-power check: raw, timestamped entries of what staff
     * actually did, not just aggregate counts. staffUuidOrNull filters to
     * one staff member; null shows everyone's most recent actions.
     */
    public void sendAuditLog(Player requester, UUID staffUuidOrNull) {
        plugin.storage().queryRecentActions(staffUuidOrNull == null ? null : staffUuidOrNull.toString(), 20, actions -> {
            if (actions.isEmpty()) {
                send(requester, "no-actions");
                return;
            }
            send(requester, "audit-title");
            var formatter = java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm");
            for (var action : actions) {
                String staffName = resolveName(UUID.fromString(action.staffUuid()));
                String targetName = action.targetUuid() != null ? resolveName(UUID.fromString(action.targetUuid())) : "-";
                String time = java.time.Instant.ofEpochMilli(action.createdAt())
                        .atZone(java.time.ZoneId.systemDefault()).format(formatter);
                String detail = action.detail() == null ? "" : " (" + action.detail() + ")";
                send(requester, "audit-row", "time", time, "staff", staffName, "type", action.actionType(), "player", targetName, "detail", detail);
            }
        });
    }

    public void sendSnapshot(Player requester, UUID targetUuid) {
        String targetName = resolveName(targetUuid);
        plugin.storage().queryLatestSnapshot(targetUuid.toString(), snapshot -> {
            if (snapshot == null) {
                send(requester, "no-snapshot", "player", targetName);
                return;
            }
            send(requester, "snapshot-title", "player", targetName);
            send(requester, "snapshot-location", "value", snapshot.locationText());
            String inv = snapshot.inventoryText();
            if (inv == null || inv.isBlank()) send(requester, "snapshot-empty");
            else send(requester, "snapshot-inventory", "value", inv);
        });
    }

    public void sendNotes(Player requester, UUID targetUuid) {
        String targetName = resolveName(targetUuid);
        plugin.storage().queryNotes(targetUuid.toString(), notes -> {
            if (notes.isEmpty()) {
                send(requester, "no-notes", "player", targetName);
                return;
            }
            send(requester, "notes-title", "player", targetName);
            for (StorageManager.NoteRow note : notes) {
                String authorName = resolveName(UUID.fromString(note.authorUuid()));
                send(requester, "note-row", "staff", authorName, "detail", note.note());
            }
        });
    }

    /**
     * Builds the daily activity report and delivers it wherever config.yml
     * says to (staff chat or console). Reuses the same queries the
     * PlaceholderAPI cache and /fs staffstats already use - one source of
     * truth for "what counts as today's activity".
     */
    public void sendDailySummary() {
        plugin.storage().querySessionsToday(sessions ->
                plugin.storage().querySanctionsToday(sanctions ->
                        plugin.storage().queryRanking(3, topStaff -> {
                            String channel = plugin.getConfig().getString("supervision.daily-summary-channel", "staffchat");
                            if ("console".equalsIgnoreCase(channel)) {
                                var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
                                dailyLines(null, sessions, sanctions, topStaff).forEach(line -> plugin.getLogger().info(plain.serialize(line)));
                            } else {
                                for (UUID uuid : plugin.staffMode().getActiveSessions().keySet()) {
                                    Player staff = plugin.getServer().getPlayer(uuid);
                                    if (staff != null) dailyLines(staff, sessions, sanctions, topStaff).forEach(staff::sendMessage);
                                }
                            }
                        })));
    }

    private java.util.List<net.kyori.adventure.text.Component> dailyLines(Player recipient, long sessions,
                                                                 long sanctions, java.util.List<StorageManager.RankingRow> topStaff) {
        var lines = new java.util.ArrayList<net.kyori.adventure.text.Component>();
        lines.add(plugin.lang().chatComponent(recipient, "supervision.daily-title"));
        lines.add(plugin.lang().chatComponent(recipient, "supervision.sessions", "count", String.valueOf(sessions)));
        lines.add(plugin.lang().chatComponent(recipient, "supervision.daily-sanctions", "count", String.valueOf(sanctions)));
        for (int i = 0; i < topStaff.size(); i++) {
            var row = topStaff.get(i);
            lines.add(plugin.lang().chatComponent(recipient, "supervision.ranking-row", "index", String.valueOf(i + 1),
                    "player", resolveName(UUID.fromString(row.staffUuid())), "count", String.valueOf(row.actionCount())));
        }
        return lines;
    }

    private void send(Player recipient, String key, String... args) {
        plugin.lang().send(recipient, "supervision." + key, args);
    }

    private String resolveName(UUID uuid) {
        String name = Bukkit.getOfflinePlayer(uuid).getName();
        return name != null ? name : uuid.toString();
    }

    private String formatDuration(long millis) {
        long totalMinutes = millis / 60000;
        long hours = totalMinutes / 60;
        long minutes = totalMinutes % 60;
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        return minutes + "m";
    }
}
