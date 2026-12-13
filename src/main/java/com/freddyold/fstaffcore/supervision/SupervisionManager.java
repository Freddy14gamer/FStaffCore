package com.freddyold.fstaffcore.supervision;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.StorageManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.UUID;

/**
 * Turns the raw numbers StorageManager queries into readable messages for
 * /fs staffstats and /fs staffstats (ranking). Kept separate from
 * StorageManager on purpose: that class only knows SQL, this one only
 * knows "what does a staff member's activity look like to an admin".
 */
public class SupervisionManager {

    private final FStaffCore plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();

    public SupervisionManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    public void sendStaffSummary(Player requester, UUID targetUuid) {
        String targetName = resolveName(targetUuid);
        plugin.storage().queryStaffSummary(targetUuid.toString(), summary -> {
            requester.sendMessage(mm.deserialize("<gold><bold>== Actividad de " + targetName + " ==</bold></gold>"));

            if (summary.totalSessions() == 0 && summary.actionsByType().isEmpty()) {
                requester.sendMessage(mm.deserialize("<gray>Sin actividad registrada todavía.</gray>"));
                return;
            }

            requester.sendMessage(mm.deserialize(
                    "<yellow>Sesiones de staff: <white>" + summary.totalSessions() + "</white></yellow>"));
            requester.sendMessage(mm.deserialize(
                    "<yellow>Tiempo total en modo staff: <white>" + formatDuration(summary.totalDurationMillis()) + "</white></yellow>"));

            if (summary.actionsByType().isEmpty()) {
                return;
            }
            requester.sendMessage(mm.deserialize("<yellow>Acciones registradas:</yellow>"));
            summary.actionsByType().forEach((type, count) ->
                    requester.sendMessage(mm.deserialize("<gray> - " + type + ": <white>" + count + "</white></gray>")));
        });
    }

    public void sendRanking(Player requester) {
        plugin.storage().queryRanking(10, rows -> {
            if (rows.isEmpty()) {
                requester.sendMessage(mm.deserialize("<gray>Todavía no hay suficiente actividad para un ranking.</gray>"));
                return;
            }
            requester.sendMessage(mm.deserialize("<gold><bold>== Staff más activo ==</bold></gold>"));
            int position = 1;
            for (StorageManager.RankingRow row : rows) {
                String name = resolveName(UUID.fromString(row.staffUuid()));
                requester.sendMessage(mm.deserialize(
                        "<yellow>" + position + ". <white>" + name + "</white> - " + row.actionCount() + " acciones</yellow>"));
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
                requester.sendMessage(mm.deserialize("<gray>Sin acciones registradas.</gray>"));
                return;
            }
            requester.sendMessage(mm.deserialize("<gold><bold>== Log de auditoría ==</bold></gold>"));
            var formatter = java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm");
            for (var action : actions) {
                String staffName = resolveName(UUID.fromString(action.staffUuid()));
                String targetName = action.targetUuid() != null ? resolveName(UUID.fromString(action.targetUuid())) : "-";
                String time = java.time.Instant.ofEpochMilli(action.createdAt())
                        .atZone(java.time.ZoneId.systemDefault()).format(formatter);
                String detail = action.detail() == null ? "" : " (" + action.detail() + ")";
                requester.sendMessage(mm.deserialize("<gray>[" + time + "] <white>" + staffName + "</white> - "
                        + action.actionType() + " -> <white>" + targetName + "</white>" + detail + "</gray>"));
            }
        });
    }

    public void sendSnapshot(Player requester, UUID targetUuid) {
        String targetName = resolveName(targetUuid);
        plugin.storage().queryLatestSnapshot(targetUuid.toString(), snapshot -> {
            if (snapshot == null) {
                requester.sendMessage(mm.deserialize("<gray>Sin snapshots guardados de " + targetName + ".</gray>"));
                return;
            }
            requester.sendMessage(mm.deserialize("<gold><bold>== Último snapshot de " + targetName + " ==</bold></gold>"));
            requester.sendMessage(mm.deserialize("<yellow>Ubicación: <white>" + snapshot.locationText() + "</white></yellow>"));
            String inv = snapshot.inventoryText();
            requester.sendMessage(mm.deserialize("<yellow>Inventario: <white>" + (inv == null || inv.isBlank() ? "(vacío)" : inv) + "</white></yellow>"));
        });
    }

    public void sendNotes(Player requester, UUID targetUuid) {
        String targetName = resolveName(targetUuid);
        plugin.storage().queryNotes(targetUuid.toString(), notes -> {
            if (notes.isEmpty()) {
                requester.sendMessage(mm.deserialize("<gray>Sin notas sobre " + targetName + " todavía.</gray>"));
                return;
            }
            requester.sendMessage(mm.deserialize("<gold><bold>== Notas sobre " + targetName + " ==</bold></gold>"));
            for (StorageManager.NoteRow note : notes) {
                String authorName = resolveName(UUID.fromString(note.authorUuid()));
                requester.sendMessage(mm.deserialize(
                        "<gray> - <white>" + authorName + "</white>: " + note.note() + "</gray>"));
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
                            var lines = new java.util.ArrayList<net.kyori.adventure.text.Component>();
                            lines.add(mm.deserialize("<gold><bold>== Resumen diario de FStaff Core ==</bold></gold>"));
                            lines.add(mm.deserialize("<yellow>Sesiones de staff hoy: <white>" + sessions + "</white></yellow>"));
                            lines.add(mm.deserialize("<yellow>Sanciones aplicadas hoy: <white>" + sanctions + "</white></yellow>"));
                            if (!topStaff.isEmpty()) {
                                lines.add(mm.deserialize("<yellow>Staff más activo:</yellow>"));
                                for (var row : topStaff) {
                                    lines.add(mm.deserialize("<gray> - " + resolveName(UUID.fromString(row.staffUuid()))
                                            + ": " + row.actionCount() + " acciones</gray>"));
                                }
                            }
                            deliver(lines);
                        })));
    }

    private void deliver(java.util.List<net.kyori.adventure.text.Component> lines) {
        String channel = plugin.getConfig().getString("supervision.daily-summary-channel", "staffchat");
        if ("console".equalsIgnoreCase(channel)) {
            lines.forEach(line -> plugin.getLogger().info(net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(line)));
            return;
        }
        for (UUID uuid : plugin.staffMode().getActiveSessions().keySet()) {
            Player staff = plugin.getServer().getPlayer(uuid);
            if (staff != null) {
                lines.forEach(staff::sendMessage);
            }
        }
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
