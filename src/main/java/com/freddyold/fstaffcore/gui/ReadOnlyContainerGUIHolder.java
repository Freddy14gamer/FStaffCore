package com.freddyold.fstaffcore.gui;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

/** Marks an inventory as a silent read-only peek at a real container - every click is cancelled, no exceptions. */
public class ReadOnlyContainerGUIHolder implements FStaffGuiHolder {

    private final Player viewer;
    private Inventory inventory;

    public ReadOnlyContainerGUIHolder(Player viewer) {
        this.viewer = viewer;
    }

    public Player viewer() {
        return viewer;
    }

    void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
