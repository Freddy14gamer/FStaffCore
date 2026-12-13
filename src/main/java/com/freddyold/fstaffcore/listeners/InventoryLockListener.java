package com.freddyold.fstaffcore.listeners;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.player.PlayerDropItemEvent;

/**
 * Locks the kit in place while a player is in staff mode: items can be used
 * (right-click actions still fire normally) but not moved between slots or
 * dropped, as requested.
 */
public class InventoryLockListener implements Listener {

    private final FStaffCore plugin;

    public InventoryLockListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!plugin.staffMode().isInStaffMode(player)) {
            return;
        }
        if (!plugin.getConfig().getBoolean("kit.lock-inventory", true)) {
            return;
        }
        if (event.getAction() == InventoryAction.DROP_ALL_SLOT
                || event.getAction() == InventoryAction.DROP_ONE_SLOT) {
            event.setCancelled(true);
            return;
        }
        // Only lock the player's own inventory (the hotbar/kit), not GUIs
        // like invsee that intentionally open someone else's inventory.
        if (event.getClickedInventory() != null && event.getClickedInventory().equals(player.getInventory())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player
                && plugin.staffMode().isInStaffMode(player)
                && plugin.getConfig().getBoolean("kit.lock-inventory", true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onCreativeInventory(InventoryCreativeEvent event) {
        if (event.getWhoClicked() instanceof Player player
                && plugin.staffMode().isInStaffMode(player)
                && plugin.getConfig().getBoolean("kit.lock-inventory", true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (plugin.staffMode().isInStaffMode(player) && plugin.getConfig().getBoolean("kit.lock-inventory", true)) {
            event.setCancelled(true);
        }
    }
}
