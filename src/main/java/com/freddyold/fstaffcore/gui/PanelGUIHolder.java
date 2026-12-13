package com.freddyold.fstaffcore.gui;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

/** Marks an inventory as the /fs panel main dashboard screen. */
public class PanelGUIHolder implements FStaffGuiHolder {

    private final Player staff;
    private Inventory inventory;
    final java.util.Map<Integer, PanelAction> actions = new java.util.HashMap<>();
    long lastClick;

    public PanelGUIHolder(Player staff) {
        this.staff = staff;
    }

    public Player staff() {
        return staff;
    }

    void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
