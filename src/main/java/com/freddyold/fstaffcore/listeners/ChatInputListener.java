package com.freddyold.fstaffcore.listeners;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/**
 * The single place that checks "is this player's chat message actually an
 * answer a GUI is waiting for". Delegates to ChatInputManager, then hands
 * the result back to the main thread since chat events fire async and GUI
 * code (opening inventories) must run on the main thread.
 */
public class ChatInputListener implements Listener {

    private final FStaffCore plugin;

    public ChatInputListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        var input = plugin.chatInput().take(player);
        if (input == null) {
            return;
        }
        event.setCancelled(true);
        String message = event.getMessage();
        plugin.getServer().getScheduler().runTask(plugin, () -> input.accept(message));
    }
}
