package com.freddyold.fstaffcore.gui;

import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

/** Marks an inventory as the read-only player history panel. */
public class PlayerHistoryGUIHolder implements FStaffGuiHolder {

    private final Player viewer;
    private final OfflinePlayer target;
    private Inventory inventory;

    public PlayerHistoryGUIHolder(Player viewer, OfflinePlayer target) {
        this.viewer = viewer;
        this.target = target;
    }

    public Player viewer() {
        return viewer;
    }

    public OfflinePlayer target() {
        return target;
    }

    void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
