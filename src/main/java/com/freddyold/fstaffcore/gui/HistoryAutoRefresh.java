package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Refresca historiales abiertos solo mientras el jugador los esta viendo. */
public final class HistoryAutoRefresh {

    private static final Map<UUID, BukkitTask> TASKS = new ConcurrentHashMap<>();

    private HistoryAutoRefresh() {
    }

    static void start(FStaffCore plugin, Player viewer, Class<? extends FStaffGuiHolder> holderType,
                      Consumer<Runnable> refresh) {
        stop(viewer);
        if (!plugin.getConfig().getBoolean("gui.auto-refresh.enabled", true)) {
            return;
        }
        long interval = Math.max(20L, plugin.getConfig().getLong("gui.auto-refresh.interval-ticks", 40L));
        Inventory original = viewer.getOpenInventory().getTopInventory();
        boolean[] pending = {false};
        BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (!viewer.isOnline() || plugin.isShuttingDown()
                    || !plugin.getConfig().getBoolean("gui.auto-refresh.enabled", true)
                    || viewer.getOpenInventory().getTopInventory() != original
                    || !holderType.isInstance(viewer.getOpenInventory().getTopInventory().getHolder())) {
                stop(viewer);
                return;
            }
            if (!pending[0]) {
                pending[0] = true;
                try {
                    refresh.accept(() -> pending[0] = false);
                } catch (RuntimeException error) {
                    pending[0] = false;
                    throw error;
                }
            }
        }, interval, interval);
        TASKS.put(viewer.getUniqueId(), task);
    }

    public static void stop(Player viewer) {
        BukkitTask old = TASKS.remove(viewer.getUniqueId());
        if (old != null) {
            old.cancel();
        }
    }

    public static void stopAll() {
        TASKS.values().forEach(BukkitTask::cancel);
        TASKS.clear();
    }

    public static void restartOpen(FStaffCore plugin) {
        stopAll();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof UnifiedHistoryHolder holder)
                UnifiedHistoryGUI.resume(plugin, holder);
        }
    }
}
