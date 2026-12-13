package com.freddyold.fstaffcore.gui;

import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

/** Identifica la pantalla de historial de kicks de un jugador. */
public class KickHistoryGUIHolder implements FStaffGuiHolder {

    private final Player viewer;
    private final OfflinePlayer target;
    private final int page;
    private Inventory inventory;

    public KickHistoryGUIHolder(Player viewer, OfflinePlayer target, int page) {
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
