package com.freddyold.fstaffcore.freeze;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.SafeMessage;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** A private bilingual review sidebar; an unrelated scoreboard is never cleared. */
public class FreezeScoreboardManager {
    private static final String OBJECTIVE_NAME = "fstaff_freeze";
    static final String OLD_TITLE = "&b&lREVISION EN CURSO";
    static final List<String> OLD_LINES = List.of("&8----------------", "&fTiempo: &b{time}",
            "&7Habla con el staff", "&7No te desconectes", "&8----------------");
    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final int MAX_LINES = 15;
    private static final char[] KEYS = "0123456789abcde".toCharArray();

    private final FStaffCore plugin;
    private final Map<UUID, Long> freezeStartedAt = new HashMap<>();
    private final Map<UUID, Sidebar> sidebars = new HashMap<>();
    private BukkitTask updateTask;

    private record Sidebar(Scoreboard previous, Scoreboard isolated, Objective objective, Team[] rows) { }

    public FreezeScoreboardManager(FStaffCore plugin) { this.plugin = plugin; }

    public void show(Player player) {
        freezeStartedAt.putIfAbsent(player.getUniqueId(), System.nanoTime());
        render(player);
    }

    public void hide(Player player) {
        freezeStartedAt.remove(player.getUniqueId());
        hideBoard(player);
    }

    private void hideBoard(Player player) {
        Sidebar state = sidebars.remove(player.getUniqueId());
        if (state != null && player.getScoreboard() == state.isolated()) player.setScoreboard(state.previous());
    }

    private Sidebar create(Player player, Component title) {
        Scoreboard previous = player.getScoreboard();
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = board.registerNewObjective(OBJECTIVE_NAME, Criteria.DUMMY, title);
        objective.numberFormat(NumberFormat.blank());
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        Sidebar state = new Sidebar(previous, board, objective, new Team[MAX_LINES]);
        sidebars.put(player.getUniqueId(), state);
        player.setScoreboard(board);
        return state;
    }

    private void render(Player player) {
        if (!plugin.getConfig().getBoolean("freeze-scoreboard.enabled", true)) return;
        var started = freezeStartedAt.get(player.getUniqueId());
        if (started == null) return;
        Sidebar state = sidebars.get(player.getUniqueId());
        // Respect any other plugin deliberately changing the player's scoreboard.
        if (state != null && player.getScoreboard() != state.isolated()) return;
        String rawTitle = plugin.getConfig().getString("freeze-scoreboard.title", OLD_TITLE);
        Component title = OLD_TITLE.equals(rawTitle) ? plugin.lang().component(player, "freeze-sidebar.title")
                : format(rawTitle, "");
        if (state == null) state = create(player, title);
        else if (!state.objective().displayName().equals(title)) state.objective().displayName(title);
        String time = formatDuration(Math.max(0L, System.nanoTime() - started) / 1_000_000L);
        List<String> configured = plugin.getConfig().getStringList("freeze-scoreboard.lines");
        List<String> lines = OLD_LINES.equals(configured) ? plugin.lang().lines(player, "freeze-sidebar.lines") : configured;
        int count = Math.min(lines.size(), MAX_LINES);
        for (int i = 0; i < count; i++) {
            String text = lines.get(i);
            if (plugin.placeholderApiActive()) text = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, text);
            Component content = format(text, time);
            Team row = state.rows()[i];
            if (row == null) {
                row = state.isolated().registerNewTeam("freeze_" + i);
                row.addEntry(entry(i));
                state.rows()[i] = row;
                state.objective().getScore(entry(i)).setScore(MAX_LINES - i);
            }
            if (!row.prefix().equals(content)) row.prefix(content);
        }
        for (int i = count; i < MAX_LINES; i++) {
            Team row = state.rows()[i];
            if (row == null) continue;
            state.objective().getScore(entry(i)).resetScore();
            row.unregister();
            state.rows()[i] = null;
        }
    }

    private static String entry(int i) { return "" + ChatColor.COLOR_CHAR + KEYS[i] + ChatColor.RESET; }

    static Component format(String raw, String time) {
        String value = SafeMessage.format(raw, "time", time);
        // Existing legacy-only custom templates retain their original ampersand colors.
        return value.indexOf('<') >= 0 ? MINI.deserialize(value) : LEGACY.deserialize(value);
    }

    static String formatDuration(long millis) {
        long secs = Math.max(0L, millis) / 1000L;
        return secs < 3600L ? String.format(Locale.ROOT, "%02d:%02d", secs / 60L, secs % 60L)
                : String.format(Locale.ROOT, "%d:%02d:%02d", secs / 3600L, (secs / 60L) % 60L, secs % 60L);
    }

    public void startTask() {
        if (!plugin.getConfig().getBoolean("freeze-scoreboard.enabled", true) || updateTask != null) return;
        long interval = Math.max(1L,plugin.getConfig().getLong("freeze-scoreboard.update-interval-ticks", 20));
        updateTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (UUID uuid : freezeStartedAt.keySet()) {
                Player player = plugin.getServer().getPlayer(uuid);
                if (player != null) render(player);
            }
        }, interval, interval);
    }

    public void stopTask() {
        if (updateTask != null) { updateTask.cancel(); updateTask = null; }
        for (Player player : plugin.getServer().getOnlinePlayers()) hideBoard(player);
        freezeStartedAt.clear();
        sidebars.clear();
    }

    public void reloadSettings() {
        if (updateTask != null) { updateTask.cancel(); updateTask = null; }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!plugin.freeze().isFrozen(player)) continue;
            if (plugin.getConfig().getBoolean("freeze-scoreboard.enabled", true)) show(player);
            else hideBoard(player);
        }
        startTask();
    }

    void forgetTimer(UUID playerId) { freezeStartedAt.remove(playerId); }

    public void clearOnQuit(Player player) {
        if (plugin.freeze().isFrozen(player)) hideBoard(player);
        else hide(player);
    }
}
