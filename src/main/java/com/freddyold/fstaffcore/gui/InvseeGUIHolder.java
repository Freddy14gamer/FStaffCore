package com.freddyold.fstaffcore.gui;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

/** Marks an inventory as the read-only invsee view - every click on it is cancelled, no exceptions. */
public class InvseeGUIHolder implements FStaffGuiHolder {

    private final Player viewer;
    private Inventory inventory;
    Player target;
    Runnable back;
    long lastClick;

    public InvseeGUIHolder(Player viewer) {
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
