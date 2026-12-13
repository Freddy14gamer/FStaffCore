package com.freddyold.fstaffcore.freeze;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shows a frozen player a sidebar scoreboard with a live "how long have I
 * been frozen" timer, fully defined in config.yml (title + lines), with
 * {time} for the elapsed duration and, if PlaceholderAPI is installed,
 * any placeholder that plugin knows about. Reuses the player's personal
 * scoreboard (the same one StaffIndicatorManager set up) rather than
 * creating a second one - a scoreboard can only show one sidebar at a
 * time, but the staff indicator uses a Team (nametag color), a completely
 * separate mechanism, so the two never conflict.
 */
public class FreezeScoreboardManager {

    private static final String OBJECTIVE_NAME = "fstaff_freeze";

    private final FStaffCore plugin;
    private final Map<UUID, Long> freezeStartedAt = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> freezeEntries = new ConcurrentHashMap<>();
    private final boolean placeholderApiPresent;
    private BukkitTask updateTask;

    public FreezeScoreboardManager(FStaffCore plugin) {
        this.plugin = plugin;
        this.placeholderApiPresent = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;
    }

    public void show(Player player) {
        freezeStartedAt.putIfAbsent(player.getUniqueId(), System.currentTimeMillis());
        if (!plugin.getConfig().getBoolean("freeze-scoreboard.enabled", true)) {
            return;
        }
        render(player);
    }

    public void hide(Player player) {
        freezeStartedAt.remove(player.getUniqueId());
        hideBoard(player);
    }

    private void hideBoard(Player player) {
        Set<String> oldEntries = freezeEntries.remove(player.getUniqueId());
        if (oldEntries != null) {
            oldEntries.forEach(entry -> player.getScoreboard().resetScores(entry));
        }
        Objective existing = player.getScoreboard().getObjective(OBJECTIVE_NAME);
        if (existing != null) {
            existing.unregister();
        }
    }

    /** Called once a second (see startTask) for every currently frozen player, to refresh the live timer. */
    private void render(Player player) {
        if (!plugin.getConfig().getBoolean("freeze-scoreboard.enabled", true)) return;
        Long startedAt = freezeStartedAt.get(player.getUniqueId());
        if (startedAt == null) {
            return;
        }
        var board = player.getScoreboard();
        Objective objective = board.getObjective(OBJECTIVE_NAME);
        if (objective == null) {
            objective = board.registerNewObjective(OBJECTIVE_NAME, "dummy", colorize(plugin.getConfig().getString("freeze-scoreboard.title", "&c&lCongelado")));
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        } else {
            objective.setDisplayName(colorize(plugin.getConfig().getString("freeze-scoreboard.title", "&c&lCongelado")));
        }

        Set<String> oldEntries = freezeEntries.getOrDefault(player.getUniqueId(), Set.of());
        for (String entry : oldEntries) {
            board.resetScores(entry);
        }
        Set<String> currentEntries = new HashSet<>();

        List<String> lines = plugin.getConfig().getStringList("freeze-scoreboard.lines");
        String time = formatDuration(System.currentTimeMillis() - startedAt);
        int score = lines.size();
        for (String rawLine : lines) {
            String line = rawLine.replace("{time}", time);
            if (placeholderApiPresent && plugin.getConfig().getBoolean("integrations.placeholderapi", true)) {
                line = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, line);
            }
            line = colorize(line);
            // Scoreboard lines must be unique text - pad with invisible
            // color codes when two lines would otherwise collide (e.g. two
            // blank spacer lines).
            while (line.length() < 40 && board.getEntries().contains(line)) {
                line = line + ChatColor.RESET;
            }
            Score entry = objective.getScore(line);
            entry.setScore(score--);
            currentEntries.add(line);
        }
        freezeEntries.put(player.getUniqueId(), currentEntries);
    }

    /** One shared task for every frozen player, ticking their sidebar timer forward - consistent with the rest of the plugin's periodic-task style. */
    public void startTask() {
        if (!plugin.getConfig().getBoolean("freeze-scoreboard.enabled", true)) return;
        long interval = plugin.getConfig().getLong("freeze-scoreboard.update-interval-ticks", 20);
        if (updateTask != null) {
            return;
        }
        updateTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (freezeStartedAt.isEmpty()) {
                return;
            }
            for (UUID uuid : freezeStartedAt.keySet()) {
                Player player = plugin.getServer().getPlayer(uuid);
                if (player != null) {
                    render(player);
                }
            }
        }, interval, interval);
    }

    public void stopTask() {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        freezeStartedAt.clear();
        freezeEntries.clear();
    }

    public void reloadSettings() {
        if (updateTask != null) { updateTask.cancel(); updateTask = null; }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!plugin.freeze().isFrozen(player)) continue;
            if (plugin.getConfig().getBoolean("freeze-scoreboard.enabled", true)) {
                if (!freezeStartedAt.containsKey(player.getUniqueId())) show(player); else render(player);
            } else hideBoard(player);
        }
        startTask();
    }

    public void clearOnQuit(Player player) {
        hide(player);
    }

    private String colorize(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    private String formatDuration(long millis) {
        long totalSeconds = millis / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
}
