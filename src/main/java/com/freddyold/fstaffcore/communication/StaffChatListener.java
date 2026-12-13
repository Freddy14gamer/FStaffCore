package com.freddyold.fstaffcore.communication;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/**
 * Intercepts normal chat for players with staff chat toggled on and
 * redirects it. Runs after ChatInputListener (LOWEST) and MuteListener
 * (LOW) - ignoreCancelled means this never fires if either of those
 * already consumed the message, so a GUI answer is never leaked into
 * staff chat, and a muted staff member can't use staff chat to route
 * around their mute.
 */
public class StaffChatListener implements Listener {

    private final FStaffCore plugin;

    public StaffChatListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!plugin.staffChat().isToggled(player)) {
            return;
        }
        event.setCancelled(true);
        plugin.staffChat().broadcast(player, event.getMessage());
    }
}
