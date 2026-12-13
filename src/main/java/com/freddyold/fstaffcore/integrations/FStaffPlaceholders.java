package com.freddyold.fstaffcore.integrations;

import com.freddyold.fstaffcore.FStaffCore;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.bukkit.scheduler.BukkitTask;

/**
 * Registers %fstaffcore_...% placeholders. Only two values here need a
 * database query (sessions/sanctions today) - those are refreshed by a
 * repeating task into cached fields, since PlaceholderAPI calls onRequest
 * very frequently and must never block on I/O. Everything else reads
 * live in-memory state from the relevant manager, which is already cheap.
 */
public class FStaffPlaceholders extends PlaceholderExpansion {

    private final FStaffCore plugin;
    private volatile int cachedSessionsToday = 0;
    private volatile int cachedSanctionsToday = 0;
    private BukkitTask refreshTask;

    public FStaffPlaceholders(FStaffCore plugin) {
        this.plugin = plugin;
    }

    /** Starts the periodic refresh of the values that require a DB query. */
    public void startCacheRefresh() {
        long interval = 20L * 60L; // once a minute
        if (refreshTask != null) {
            return;
        }
        refreshTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            plugin.storage().querySessionsToday(count -> cachedSessionsToday = count);
            plugin.storage().querySanctionsToday(count -> cachedSanctionsToday = count);
        }, 0L, interval);
    }

    public void stopCacheRefresh() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
    }

    @Override
    public @NotNull String getIdentifier() {
        return "fstaffcore";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Freddyold";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offlinePlayer, @NotNull String params) {
        return switch (params.toLowerCase()) {
            case "online" -> String.valueOf(plugin.staffMode().getActiveSessions().size());
            case "vanished" -> String.valueOf(plugin.vanish().vanishedCount());
            case "supervanish_online" -> String.valueOf(plugin.vanish().superVanishedCount());
            case "investigating" -> String.valueOf(plugin.investigation().count());
            case "sessions_today" -> String.valueOf(cachedSessionsToday);
            case "sanctions_today" -> String.valueOf(cachedSanctionsToday);
            case "lang" -> resolveLang(offlinePlayer);
            default -> resolveParameterized(offlinePlayer, params);
        };
    }

    private String resolveLang(OfflinePlayer offlinePlayer) {
        if (offlinePlayer == null || !offlinePlayer.isOnline() || offlinePlayer.getPlayer() == null) {
            return "";
        }
        return plugin.lang().getPlayerLanguage(offlinePlayer.getPlayer());
    }

    /** Handles the two placeholders that take a player name as a suffix. */
    private String resolveParameterized(OfflinePlayer offlinePlayer, String params) {
        if (params.toLowerCase().startsWith("status_")) {
            String name = params.substring("status_".length());
            var target = plugin.getServer().getPlayerExact(name);
            boolean inStaffMode = target != null && plugin.staffMode().isInStaffMode(target);
            return inStaffMode ? "si" : "no";
        }
        return "";
    }
}
