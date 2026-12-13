package com.freddyold.fstaffcore.gui;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/** Nothing here is ever editable - a peek is just a look. */
public class ReadOnlyContainerGUIListener implements Listener {

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof ReadOnlyContainerGUIHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof ReadOnlyContainerGUIHolder) {
            event.setCancelled(true);
        }
    }
}
