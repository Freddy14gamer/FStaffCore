package com.freddyold.fstaffcore.commands;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.ReportRepository.State;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.Bukkit;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

/**
 * Entry point for every "/fs ..." subcommand. Kept as a router: each
 * subcommand's real logic lives in its own manager, this class only
 * validates permissions/arguments and delegates.
 */
public class CommandFS implements CommandExecutor, TabCompleter {

    private final FStaffCore plugin;
    private final StaffPreferencesCommand preferences;

    public CommandFS(FStaffCore plugin) {
        this.plugin = plugin;
        this.preferences = new StaffPreferencesCommand(plugin);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Este comando solo puede usarse en el juego.");
            return true;
        }

        if (!player.hasPermission("fstaffmode.use")) {
            plugin.lang().send(player, "general.no-permission");
            return true;
        }

        if (args.length == 0) {
            plugin.staffMode().toggle(player);
            return true;
        }

        switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
            case "supervanish", "sv" -> {
                if (!player.hasPermission("fstaffmode.supervanish")) {
                    plugin.lang().send(player, "general.no-permission");
                    return true;
                }
                plugin.vanish().toggleSuperVanish(player);
            }
            case "lang", "idioma" -> preferences.legacyLanguage(player, args);
            case "preferencias", "prefs", "pref", "preferences" -> preferences.run(player, args);
            case "list" -> handleList(player);
            case "sanciones" -> handleSanctions(player, args);
            case "ayuda", "help" -> {
                com.freddyold.fstaffcore.reports.ReportStatus.help(plugin,player);
                preferences.help(player);
            }
            case "panel" -> com.freddyold.fstaffcore.gui.PanelGUI.openMain(plugin, player);
            case "config" -> handleConfig(player);
            case "reload" -> handleReload(player);
            case "staffstats" -> handleStaffStats(player, args);
            case "revisando" -> handleInvestigating(player, args);
            case "undo" -> handleUndo(player);
            case "credits" -> handleCredits(player);
            case "hidevanished" -> handleHideVanished(player);
            case "rangos", "ranks" -> handleRanks(player);
            case "promote", "promover" -> handlePromote(player, args);
            case "demote", "degradar" -> handleDemote(player, args);
            case "historial" -> handleHistory(player, args);
            case "reportes", "reports" -> handleReports(player, args);
            case "build" -> handleBuildMode(player);
            case "auditlog" -> handleAuditLog(player, args);
            case "diagnostics", "diag" -> handleDiagnostics(player, args);
            case "esp" -> handleEsp(player);
            case "watch" -> handleWatch(player, args);
            case "compare" -> handleCompare(player, args);
            case "snapshot" -> handleSnapshot(player, args);
            case "freeze-ban" -> handleFreezeDisconnectBan(player, args);
            default -> plugin.lang().send(player, "general.unknown-subcommand");
        }
        return true;
    }

    private void handleWatch(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.watch")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (!plugin.getConfig().getBoolean("supervision.watch-mode-enabled", true)) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.lang().send(player, "chat-feedback.usage", "command", "/fs watch <staff>");
            return;
        }
        Player target = plugin.getServer().getPlayer(args[1]);
        if (target == null) {
            plugin.lang().send(player, "chat-feedback.player-offline");
            return;
        }
        boolean nowWatching = plugin.watch().toggle(player, target);
        plugin.lang().send(player, nowWatching ? "watch.now-watching" : "watch.stopped-watching", "player", target.getName());
    }

    private void handleCompare(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.analyzer")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 3) {
            plugin.lang().send(player, "chat-feedback.usage", "command", "/fs compare <jugador1> <jugador2>");
            return;
        }
        Player target1 = plugin.getServer().getPlayer(args[1]);
        Player target2 = plugin.getServer().getPlayer(args[2]);
        if (target1 == null || target2 == null) {
            plugin.lang().send(player, "chat-feedback.players-offline");
            return;
        }
        plugin.analyzer().compareAndReport(player, target1, target2);
    }

    private void handleSnapshot(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.logs")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.lang().send(player, "chat-feedback.usage", "command", "/fs snapshot <jugador>");
            return;
        }
        Player target = plugin.getServer().getPlayer(args[1]);
        java.util.UUID targetUuid = target != null ? target.getUniqueId() : plugin.getServer().getOfflinePlayer(args[1]).getUniqueId();
        plugin.supervision().sendSnapshot(player, targetUuid);
    }

    private void handleFreezeDisconnectBan(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.freeze") || args.length < 2) {
            plugin.lang().send(player, "freeze.disconnect-ban-not-found");
            return;
        }
        if (!plugin.freeze().confirmDisconnectBan(player, args[1])) {
            plugin.lang().send(player, "freeze.disconnect-ban-not-found");
        }
    }

    private void handleCredits(Player player) {
        plugin.lang().send(player, "credits.line");
        plugin.storage().countEasterEggTriggers(com.freddyold.fstaffcore.easteregg.FreddyoldEasterEgg.ID, count -> {
            if (count > 0) {
                plugin.lang().send(player, "credits.thanked-count", "count", String.valueOf(count));
            }
        });
    }

    /** Muestra un diagnostico local sin exponer datos privados del staff. */
    private void handleDiagnostics(Player player, String[] args) {
        if (!canViewDiagnostics(player)) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        String version = plugin.getDescription().getVersion();
        String javaVersion = Runtime.version().toString();
        int queued = plugin.storage().queuedOperations();
        if (args.length == 2 && args[1].equalsIgnoreCase("compact")) {
            plugin.storage().probeDatabase(elapsedMs -> {
                if (!canViewDiagnostics(player)) return;
                plugin.lang().send(player, "config-editor.diag-compact", "version", version, "java", javaVersion,
                        "storage", storageStatus(player, elapsedMs), "queued", Integer.toString(queued),
                        "latency", elapsedMs == null ? "-" : elapsedMs + " ms");
            });
            return;
        }
        boolean luckPerms = Bukkit.getPluginManager().getPlugin("LuckPerms") != null;
        boolean placeholderApi = plugin.placeholderApiActive();
        boolean worldEdit = Bukkit.getPluginManager().getPlugin("WorldEdit") != null
                || Bukkit.getPluginManager().getPlugin("FastAsyncWorldEdit") != null;
        plugin.lang().send(player, "config-editor.diag-title");
        plugin.lang().send(player, "config-editor.diag-version", "version", version, "java", System.getProperty("java.version"));
        plugin.lang().send(player, "config-editor.diag-server", "server", Bukkit.getVersion());
        plugin.lang().send(player, "config-editor.diag-server-uptime", "duration",
                formatUptime(ManagementFactory.getRuntimeMXBean().getUptime()));
        plugin.lang().send(player, "config-editor.diag-plugin-uptime", "duration", formatUptime(plugin.uptimeMillis()));
        plugin.lang().send(player, "config-editor.diag-db-queue", "count", Integer.toString(queued));
        boolean[] active = {luckPerms, placeholderApi, worldEdit};
        String[] names = {"LuckPerms", "PlaceholderAPI", "WorldEdit"};
        for (int i = 0; i < names.length; i++) plugin.lang().send(player, "config-editor.diag-integration", "name", names[i],
                "state", plugin.lang().text(player, active[i] ? "config-editor.diag-active" : "config-editor.diag-optional"));
        var manager = plugin.configuration();
        Boolean configHealthy;
        try {
            var disk = com.freddyold.fstaffcore.config.ConfigurationFiles.read(plugin.getDataFolder().toPath().resolve("config.yml"));
            // Usa los valores ya migrados para las claves nuevas que faltan en un archivo antiguo.
            com.freddyold.fstaffcore.config.ConfigurationFiles.mergeMissing(disk, (org.bukkit.configuration.file.YamlConfiguration) plugin.getConfig());
            var issues = manager.schema().validate(disk);
            issues.stream().limit(8).forEach(issue -> plugin.lang().send(player, "config-editor.issue", "path", issue.path(), "rule",
                    com.freddyold.fstaffcore.gui.ConfigGUIListener.describeRule(plugin, player, issue.rule())));
            var warnings = manager.schema().warnings(disk);
            if (manager.restartRequired()) plugin.lang().send(player, "config-editor.result-restart-required");
            warnings.stream().limit(8).forEach(warning -> plugin.lang().send(player, "config-editor.diag-warning", "detail", warning));
            if (!com.freddyold.fstaffcore.config.ConfigurationManager.sameValues(disk, (org.bukkit.configuration.file.YamlConfiguration) plugin.getConfig()))
                plugin.lang().send(player, "config-editor.result-conflict");
            configHealthy = issues.isEmpty() && !manager.restartRequired();
        } catch (Exception error) {
            plugin.lang().send(player, "config-editor.result-file");
            configHealthy = null;
        }
        final Boolean checkedConfig = configHealthy;
        plugin.storage().probeDatabase(elapsedMs -> {
            if (!canViewDiagnostics(player)) return;
            plugin.lang().send(player, "config-editor.diag-storage", "state", storageStatus(player, elapsedMs));
            if (elapsedMs == null) {
                plugin.lang().send(player, "config-editor.diag-db-probe-error");
            } else {
                plugin.lang().send(player, "config-editor.diag-db-probe-ok", "ms", Long.toString(elapsedMs));
            }
            if (checkedConfig != null) {
                plugin.lang().send(player, checkedConfig && storageAvailable(elapsedMs)
                        ? "config-editor.diag-ok" : "config-editor.diag-errors");
            }
        });
    }

    private boolean canViewDiagnostics(Player player) {
        return StaffAuthorization.canView(player, "fstaffmode.use")
                && StaffAuthorization.canView(player, "fstaffmode.diagnostics");
    }

    private boolean storageAvailable(Long elapsedMs) {
        return plugin.storage().isReady() && elapsedMs != null;
    }

    private String storageStatus(Player player, Long elapsedMs) {
        return plugin.lang().text(player, storageAvailable(elapsedMs)
                ? "config-editor.diag-ready" : "config-editor.diag-failed");
    }

    static String formatUptime(long millis) {
        long seconds = Math.max(0, millis) / 1_000;
        List<String> parts = new ArrayList<>(4);
        if (seconds >= 86_400) parts.add(seconds / 86_400 + "d");
        if (seconds / 3_600 % 24 != 0) parts.add(seconds / 3_600 % 24 + "h");
        if (seconds / 60 % 60 != 0) parts.add(seconds / 60 % 60 + "m");
        if (seconds % 60 != 0 || parts.isEmpty()) parts.add(seconds % 60 + "s");
        return String.join(" ", parts);
    }

    private void handleReload(Player player) {
        com.freddyold.fstaffcore.gui.ConfigGUIListener.sendResult(plugin, player, plugin.configuration().reload(player));
    }

    private String status(boolean enabled) {
        return enabled ? "<green>detectado</green>" : "<dark_gray>no instalado</dark_gray>";
    }

    private void handleEsp(Player player) {
        if (!player.hasPermission("fstaffmode.esp")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        boolean nowEnabled = plugin.esp().toggle(player);
        plugin.lang().send(player, nowEnabled ? "esp.enabled" : "esp.disabled");
    }

    private void handleDemote(Player player, String[] args) {
        if (!com.freddyold.fstaffcore.util.StaffAuthorization.canExecute(player, "fstaffmode.ranks")) {
            plugin.lang().send(player, "general.no-permission"); return;
        }
        if (!com.freddyold.fstaffcore.util.StaffAuthorization.canView(player, "fstaffmode.ranks")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.lang().send(player, "chat-feedback.usage", "command", "/fs demote <jugador>");
            return;
        }
        Player target = plugin.getServer().getPlayer(args[1]);
        java.util.UUID targetUuid = target != null ? target.getUniqueId() : plugin.getServer().getOfflinePlayer(args[1]).getUniqueId();
        String currentRank = plugin.ranks().provider(player).getPlayerRank(targetUuid);
        String previousRank = plugin.ranks().provider(player).getPreviousRank(currentRank);
        if (previousRank == null) {
            plugin.lang().send(player, "chat-feedback.rank-lowest");
            return;
        }
        plugin.ranks().provider(player).assignPlayerToRank(targetUuid, args[1], previousRank, null, () ->
                plugin.lang().send(player, "chat-feedback.rank-demoted", "player", args[1], "rank", previousRank));
    }

    private void handlePromote(Player player, String[] args) {
        if (!com.freddyold.fstaffcore.util.StaffAuthorization.canExecute(player, "fstaffmode.ranks")) {
            plugin.lang().send(player, "general.no-permission"); return;
        }
        if (!com.freddyold.fstaffcore.util.StaffAuthorization.canView(player, "fstaffmode.ranks")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.lang().send(player, "chat-feedback.usage", "command", "/fs promote <jugador>");
            return;
        }
        Player target = plugin.getServer().getPlayer(args[1]);
        java.util.UUID targetUuid = target != null ? target.getUniqueId() : plugin.getServer().getOfflinePlayer(args[1]).getUniqueId();
        String currentRank = plugin.ranks().provider(player).getPlayerRank(targetUuid);
        String nextRank = plugin.ranks().provider(player).getNextRank(currentRank);
        if (nextRank == null) {
            plugin.lang().send(player, "chat-feedback.rank-highest");
            return;
        }
        plugin.ranks().provider(player).assignPlayerToRank(targetUuid, args[1], nextRank, null, () ->
                plugin.lang().send(player, "chat-feedback.rank-promoted", "player", args[1], "rank", nextRank));
    }

    private void handleRanks(Player player) {
        if (!com.freddyold.fstaffcore.util.StaffAuthorization.canView(player, "fstaffmode.ranks")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        com.freddyold.fstaffcore.gui.RankGUI.openRankList(plugin, player);
    }

    private void handleInvestigating(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.notas")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.lang().send(player, "chat-feedback.usage", "command", "/fs revisando <jugador>");
            return;
        }
        Player target = plugin.getServer().getPlayer(args[1]);
        if (target == null) {
            plugin.lang().send(player, "chat-feedback.player-offline");
            return;
        }
        plugin.investigation().toggle(player, target);
    }

    private void handleUndo(Player player) {
        if (!player.hasPermission("fstaffmode.freeze")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        boolean reverted = plugin.freeze().undo(player);
        plugin.lang().send(player, reverted ? "undo.reverted" : "undo.nothing-to-undo");
    }

    private void handleHideVanished(Player player) {
        if (!player.hasPermission("fstaffmode.hidevanished")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            if (plugin.vanish().isVanished(online)) {
                plugin.vanish().refreshVisibility(online);
            }
        }
    }

    private void handleAuditLog(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.auditlog")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        java.util.UUID staffUuid = null;
        if (args.length >= 2) {
            Player target = plugin.getServer().getPlayer(args[1]);
            staffUuid = target != null ? target.getUniqueId() : plugin.getServer().getOfflinePlayer(args[1]).getUniqueId();
        }
        plugin.supervision().sendAuditLog(player, staffUuid);
    }

    private void handleBuildMode(Player player) {
        if (!plugin.staffMode().isInStaffMode(player)) {
            plugin.lang().send(player,"buildmode.requires-staff");
            return;
        }
        Boolean nowEnabled = plugin.buildMode().toggle(player);
        if (nowEnabled == null) {
            plugin.lang().send(player, "general.no-permission");
        } else {
            plugin.lang().send(player, nowEnabled ? "buildmode.enabled" : "buildmode.disabled");
        }
    }

    private void handleReports(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.use")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length == 1) {
            com.freddyold.fstaffcore.gui.ReportGUI.open(plugin, player);
            return;
        }
        if (args[1].equalsIgnoreCase("stats") || args[1].equalsIgnoreCase("resumen")) {
            com.freddyold.fstaffcore.gui.ReportGUI.summary(plugin,player);
            return;
        }
        if (args[1].equalsIgnoreCase("resolver") || args[1].equalsIgnoreCase("resolve")) {
            if (!com.freddyold.fstaffcore.util.StaffAuthorization.canExecute(player, "fstaffmode.use")) {
                plugin.lang().send(player, "general.no-permission"); return;
            }
            if (args.length < 3) {
                plugin.lang().send(player, "suite.usage");
                return;
            }
            int id;
            try {
                id = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                plugin.lang().send(player, "suite.usage");
                return;
            }
            if (id <= 0) {
                plugin.lang().send(player, "suite.usage");
                return;
            }
            plugin.storage().decideReport(id, player.getName(), State.RESOLVED, result -> {
                if (!StaffAuthorization.canView(player, "fstaffmode.use")) return;
                String key = result == null ? "suite.error" : result ? "suite.done" : "suite.stale";
                plugin.lang().send(player, key, "id", Integer.toString(id));
            });
            return;
        }
        plugin.storage().loadPendingReports(10, reports -> {
            if (!StaffAuthorization.canView(player, "fstaffmode.use")) return;
            if (reports == null) {
                plugin.lang().send(player, "tracking.error");
                return;
            }
            if (reports.isEmpty()) {
                plugin.lang().send(player, "suite.empty");
                return;
            }
            plugin.lang().send(player, "suite.inbox");
            for (var report : reports) {
                plugin.lang().send(player, "suite.chat-row", "id", String.valueOf(report.id()),
                        "author", report.reporterName(), "player", report.targetName(), "reason", report.reason());
            }
        });
    }

    private void handleHistory(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.logs")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.lang().send(player, "chat-feedback.usage", "command", "/fs historial <jugador>");
            return;
        }
        Player online = plugin.getServer().getPlayer(args[1]);
        org.bukkit.OfflinePlayer target = online != null ? online : plugin.getServer().getOfflinePlayer(args[1]);
        com.freddyold.fstaffcore.gui.PlayerHistoryGUI.open(plugin, player, target);
    }

    private void handleStaffStats(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.supervise")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.supervision().sendRanking(player);
            return;
        }
        Player target = plugin.getServer().getPlayer(args[1]);
        java.util.UUID targetUuid = target != null ? target.getUniqueId()
                : plugin.getServer().getOfflinePlayer(args[1]).getUniqueId();
        plugin.supervision().sendStaffSummary(player, targetUuid);
    }

    private void handleConfig(Player player) {
        if (!player.hasPermission("fstaffmode.config")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        com.freddyold.fstaffcore.gui.ConfigGUI.openCategories(plugin, player);
    }

    private void handleSanctions(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.sanciones")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.lang().send(player, "chat-feedback.usage", "command", "/fs sanciones <jugador> | /fs sanciones aprobar <id>");
            return;
        }
        if (args[1].equalsIgnoreCase("aprobar")) {
            if (args.length < 3) {
                plugin.lang().send(player, "chat-feedback.usage", "command", "/fs sanciones aprobar <id>");
                return;
            }
            plugin.sanctions().approve(player, args[2]);
            return;
        }
        Player target = plugin.getServer().getPlayer(args[1]);
        if (target == null) {
            plugin.lang().send(player, "chat-feedback.player-offline");
            return;
        }
        plugin.sanctions().startDraft(player, target);
        com.freddyold.fstaffcore.gui.SanctionsGUI.openTypeMenu(plugin, player);
    }

    private void handleList(Player player) {
        boolean canSeeSuperVanish = player.hasPermission("fstaffmode.supervanish");
        StringBuilder builder = new StringBuilder();
        plugin.staffMode().getActiveSessions().keySet().forEach(uuid -> {
            Player online = plugin.getServer().getPlayer(uuid);
            if (online == null) {
                return;
            }
            if (plugin.vanish().isSuperVanished(online) && !canSeeSuperVanish) {
                return;
            }
            builder.append(online.getName()).append(" ");
        });
        if (builder.isEmpty()) plugin.lang().send(player, "chat-feedback.staff-none");
        else plugin.lang().send(player, "chat-feedback.staff-active", "list", builder.toString().trim());
    }

    private static final List<String> PLAYER_TARGET_SUBCOMMANDS = List.of("sanciones", "staffstats", "revisando", "watch", "compare", "snapshot", "promote", "promover", "historial", "auditlog", "demote", "degradar");

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player viewer) || !com.freddyold.fstaffcore.util.StaffAuthorization.canView(viewer, "fstaffmode.use")) return List.of();
        if (args.length == 0) return List.of();
        if (args.length == 1) {
            return List.of("supervanish", "lang", "list", "sanciones", "panel", "config", "staffstats",
                    "revisando", "undo", "credits", "hidevanished", "rangos", "ranks", "esp", "watch", "compare", "snapshot",
                    "help", "ayuda", "promote", "demote", "historial", "reportes", "reports", "build", "auditlog", "diagnostics", "reload",
                    "preferencias", "prefs", "pref", "preferences", "idioma");
        }
        if (StaffPreferencesCommand.COMMANDS.contains(args[0].toLowerCase(java.util.Locale.ROOT))
                || args[0].equalsIgnoreCase("lang") || args[0].equalsIgnoreCase("idioma")) {
            return preferences.complete(viewer, args);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("diagnostics") || args[0].equalsIgnoreCase("diag"))
                && canViewDiagnostics(viewer) && "compact".startsWith(args[1].toLowerCase(java.util.Locale.ROOT))) {
            return List.of("compact");
        }
        if ((args.length == 2 || args.length == 3) && PLAYER_TARGET_SUBCOMMANDS.contains(args[0].toLowerCase(java.util.Locale.ROOT))) {
            // El autocompletado tampoco revela a quienes el jugador no puede ver.
            return plugin.getServer().getOnlinePlayers().stream().filter(viewer::canSee).map(Player::getName)
                    .filter(name -> name.toLowerCase(java.util.Locale.ROOT).startsWith(args[args.length - 1].toLowerCase(java.util.Locale.ROOT))).toList();
        }
        return new ArrayList<>();
    }
}
