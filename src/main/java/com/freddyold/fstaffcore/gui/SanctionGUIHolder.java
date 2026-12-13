package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.sanctions.PendingSanction;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;
import java.util.EnumMap;
import java.util.Map;
import java.util.HashMap;

/** El borrador y las opciones visibles quedan vinculados a la misma pantalla. */
public final class SanctionGUIHolder implements FStaffGuiHolder {
    public enum Stage { TYPE, DURATION, REASON, ANNOUNCE, CONFIRM }
    Stage stage;
    final Player staff;
    PendingSanction draft;
    Inventory inventory;
    int page, pages = 1;
    long lastClick;
    boolean queued;
    boolean awaitingChat;
    SanctionFlow.Review review;
    final Map<Integer, String> durations = new HashMap<>();
    final Map<Integer, Map<?, ?>> reasons = new HashMap<>();
    final Map<Integer, Stage> previousSteps = new HashMap<>();
    final Map<Stage, Integer> savedPages = new EnumMap<>(Stage.class);
    public SanctionGUIHolder(Stage stage, Player staff) { this.stage = stage; this.staff = staff; }
    public Stage stage() { return stage; }
    public Player staff() { return staff; }

    void moveTo(Stage destination) {
        savedPages.put(stage, page);
        stage = destination;
        page = savedPages.getOrDefault(destination, 0);
        review = null;
    }

    void setInventory(Inventory inventory) { this.inventory = inventory; }
    @Override public @NotNull Inventory getInventory() { return inventory; }
}
