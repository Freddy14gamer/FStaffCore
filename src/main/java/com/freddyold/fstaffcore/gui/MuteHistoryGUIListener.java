package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

/** Mantiene la pantalla de mutes en modo lectura y controla sus botones. */
public class MuteHistoryGUIListener implements Listener {

    private final FStaffCore plugin;

    public MuteHistoryGUIListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MuteHistoryGUIHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !player.equals(holder.viewer())) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == HistoryGuiLayout.BACK_SLOT) {
            plugin.getServer().getScheduler().runTask(plugin,
                    () -> PlayerHistoryGUI.open(plugin, player, holder.target()));
        } else if (slot == HistoryGuiLayout.PREVIOUS_SLOT && holder.page() > 0) {
            plugin.getServer().getScheduler().runTask(plugin,
                    () -> MuteHistoryGUI.open(plugin, player, holder.target(), holder.page() - 1));
        } else if (slot == HistoryGuiLayout.NEXT_SLOT) {
            plugin.getServer().getScheduler().runTask(plugin,
                    () -> MuteHistoryGUI.open(plugin, player, holder.target(), holder.page() + 1));
        }
    }
}
