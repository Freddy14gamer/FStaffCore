package com.freddyold.fstaffcore.freeze;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/** El chat de revision es privado y se entrega en el hilo del servidor. */
public final class FreezeChatListener implements Listener {
    private final FStaffCore plugin;
    public FreezeChatListener(FStaffCore plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!plugin.freeze().isFrozen(player) || !plugin.getConfig().getBoolean("freeze-chat.enabled", true)) return;
        event.setCancelled(true);
        String message = event.getMessage();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!StaffAuthorization.sameSession(player) || !plugin.freeze().isFrozen(player)) return;
            String mode = plugin.getConfig().getString("freeze-chat.mode", "direct");
            if ("direct".equals(mode)) {
                var id = plugin.freeze().frozenBy(player.getUniqueId());
                Player staff = id == null ? null : plugin.getServer().getPlayer(id);
                if (staff != null && staff != player && StaffAuthorization.canView(staff, "fstaffmode.freeze")) deliver(staff, player, message);
            } else {
                double radius = plugin.getConfig().getDouble("freeze-chat.radius-blocks", 10);
                var location = player.getLocation();
                for (var uuid : plugin.staffMode().getActiveSessions().keySet()) {
                    Player staff = plugin.getServer().getPlayer(uuid);
                    if (staff != null && staff != player && StaffAuthorization.canView(staff, "fstaffmode.freeze")
                            && staff.getWorld() == player.getWorld() && staff.getLocation().distanceSquared(location) <= radius * radius)
                        deliver(staff, player, message);
                }
            }
            deliver(player, player, message);
        });
    }
    private void deliver(Player viewer, Player source, String message) {
        plugin.lang().send(viewer, "review-chat.message", "player", source.getName(), "message", message);
    }
}
