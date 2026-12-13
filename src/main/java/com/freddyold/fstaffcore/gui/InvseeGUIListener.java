package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/** Cancela tambien Q, teclas numericas y clics en el inventario inferior. */
public class InvseeGUIListener implements Listener {

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof InvseeGUIHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || player != holder.viewer() || player.getOpenInventory().getTopInventory() != holder.getInventory()) return;
        int slot = event.getRawSlot();
        if (event.getClick() != ClickType.LEFT || (slot != 42 && slot != 45 && slot != 53)) return;
        var plugin = FStaffCore.getInstance();
        long now = System.nanoTime();
        if (now - holder.lastClick < plugin.getConfig().getLong("gui.click-cooldown-ms", 250) * 1_000_000L) return;
        holder.lastClick = now;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!StaffAuthorization.sameSession(player) || player.getOpenInventory().getTopInventory() != holder.getInventory()) return;
            if (slot == 53 || !StaffAuthorization.canView(player, "fstaffmode.invsee")) player.closeInventory();
            else if (slot == 42) InvseeGUI.refresh(holder);
            else if (holder.back != null) holder.back.run();
            else PanelGUI.openMain(plugin, player);
        });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof InvseeGUIHolder) {
            event.setCancelled(true);
        }
    }
}
