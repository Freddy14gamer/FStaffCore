package com.freddyold.fstaffcore.gui;

import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

/** Marks the read-only ban-history screen for one player. */
public class BanHistoryGUIHolder implements FStaffGuiHolder {

    private final Player viewer;
    private final OfflinePlayer target;
    private final int page;
    private Inventory inventory;

    public BanHistoryGUIHolder(Player viewer, OfflinePlayer target, int page) {
        this.viewer = viewer;
        this.target = target;
        this.page = page;
    }

    public Player viewer() {
        return viewer;
    }

    public OfflinePlayer target() {
        return target;
    }

    public int page() {
        return page;
    }

    void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
