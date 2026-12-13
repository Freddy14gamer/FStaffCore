package com.freddyold.fstaffcore.sanctions;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/**
 * Blocks chat messages from muted players. Kept separate from
 * SanctionManager itself so the "what happens on chat" concern doesn't mix
 * with "how a sanction gets applied".
 */
public class MuteListener implements Listener {

    private final FStaffCore plugin;

    public MuteListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        var player = event.getPlayer();
        var uuid = player.getUniqueId();
        if (!plugin.mute().isMuted(uuid)) {
            return;
        }
        event.setCancelled(true);
        if (plugin.mute().isPermanent(uuid)) {
            plugin.lang().send(player, "sanctions.you-are-muted-permanent");
        } else {
            plugin.lang().send(player, "sanctions.you-are-muted-timed",
                    "time", formatDuration(plugin.mute().remainingMillis(uuid)));
        }
    }

    private String formatDuration(long millis) {
        long totalSeconds = millis / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        if (minutes > 0) {
            return minutes + "m " + seconds + "s";
        }
        return seconds + "s";
    }
}
