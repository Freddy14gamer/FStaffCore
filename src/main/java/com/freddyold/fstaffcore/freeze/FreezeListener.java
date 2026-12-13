package com.freddyold.fstaffcore.freeze;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerMoveEvent;

/**
 * Enforces freeze: no movement (only head rotation allowed), no attacking
 * others while frozen (the bug we saw in other plugins), and no commands
 * except a small allow-list (handled via config).
 */
public class FreezeListener implements Listener {

    private final FStaffCore plugin;

    public FreezeListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!plugin.freeze().isFrozen(player)) {
            return;
        }
        if (event.getFrom().getX() != event.getTo().getX()
                || event.getFrom().getY() != event.getTo().getY()
                || event.getFrom().getZ() != event.getTo().getZ()) {
            event.setTo(event.getFrom());
        }
    }

    /**
     * Two directions: a frozen player can't attack (the bug we saw in
     * other plugins), and now nobody can attack THEM either - a helplessly
     * frozen suspect shouldn't be killable by another player or a mob
     * while they can't even move to defend themselves.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player damager && plugin.freeze().isFrozen(damager)) {
            event.setCancelled(true);
            return;
        }
        if (event.getEntity() instanceof Player victim && plugin.freeze().isFrozen(victim)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!plugin.freeze().isFrozen(player)) {
            return;
        }
        if (!plugin.getConfig().getBoolean("freeze.block-commands-while-frozen", true)) {
            return;
        }
        String command = event.getMessage().split(" ")[0].toLowerCase().replace("/", "");
        if (!plugin.getConfig().getStringList("freeze.allowed-commands").contains(command)) {
            event.setCancelled(true);
            plugin.lang().send(player, "freeze.command-blocked");
        }
    }
}
