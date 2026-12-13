package com.freddyold.fstaffcore.gui;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/** Una duracion nula significa permanente; volver no aplica ningun cambio. */
public class DurationPickerHolder implements FStaffGuiHolder {

    private final Player viewer;
    private final Consumer<Long> onPick;
    final Runnable onCancel;
    private Inventory inventory;
    int page, pages = 1;
    long lastClick;
    boolean submitted;
    java.util.List<String> durations = java.util.List.of();
    final java.util.Map<Integer, String> entries = new java.util.HashMap<>();

    public DurationPickerHolder(Player viewer, Consumer<Long> onPick) {
        this(viewer, onPick, null);
    }
    public DurationPickerHolder(Player viewer, Consumer<Long> onPick, Runnable onCancel) {
        this.viewer = viewer;
        this.onPick = onPick;
        this.onCancel = onCancel;
    }

    public Player viewer() {
        return viewer;
    }

    public Consumer<Long> onPick() {
        return onPick;
    }

    void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
