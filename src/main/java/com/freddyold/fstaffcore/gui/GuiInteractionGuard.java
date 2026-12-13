package com.freddyold.fstaffcore.gui;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.EventPriority;
import org.bukkit.entity.Player;

/** Impide mover objetos dentro de cualquier GUI propia del plugin. */
public final class GuiInteractionGuard implements Listener {

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {
            var plugin = com.freddyold.fstaffcore.FStaffCore.getInstance();
            if (plugin != null && plugin.chatInput() != null) plugin.chatInput().cancel(player);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof FStaffGuiHolder
                && event.getPlayer() instanceof Player player) {
            HistoryAutoRefresh.stop(player);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof FStaffGuiHolder) {
            event.setCancelled(true);
        }
    }
}
