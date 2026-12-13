package com.freddyold.fstaffcore.gui;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Consumer;

/** Estado por vista. Los clics apuntan a las sesiones que se mostraron, nunca a una lista nueva. */
public class GenericPlayerSelectorHolder implements FStaffGuiHolder {
    private final Player viewer;
    private final Consumer<Player> onSelect;
    private final Runnable onCancel;
    private List<Player> candidates;
    private final String titleMiniMessage;
    private Inventory inventory;
    final boolean publicView;
    int page;
    long lastClick;
    boolean submitted, sameWorld, descending;
    String search = "";

    public GenericPlayerSelectorHolder(Player viewer, Consumer<Player> onSelect, Runnable onCancel, List<Player> candidates,
                                       String titleMiniMessage, int page) {
        this(viewer, onSelect, onCancel, candidates, titleMiniMessage, page, false);
    }

    GenericPlayerSelectorHolder(Player viewer, Consumer<Player> onSelect, Runnable onCancel, List<Player> candidates,
                                String titleMiniMessage, int page, boolean publicView) {
        this.viewer = viewer;
        this.onSelect = onSelect;
        this.onCancel = onCancel;
        this.candidates = List.copyOf(candidates);
        this.titleMiniMessage = titleMiniMessage;
        this.page = page;
        this.publicView = publicView;
    }

    public Player viewer() { return viewer; }
    public Consumer<Player> onSelect() { return onSelect; }
    public Runnable onCancel() { return onCancel; }
    public List<Player> candidates() { return candidates; }
    public String titleMiniMessage() { return titleMiniMessage; }
    public int page() { return page; }
    void setInventory(Inventory inventory) { this.inventory = inventory; }
    void setCandidates(List<Player> candidates) { this.candidates = List.copyOf(candidates); }

    Player at(int slot) {
        int index = GuiPage.index(slot);
        var range = GuiPage.of(candidates.size(), page);
        return index < 0 || range.start() + index >= range.end() ? null : candidates.get(range.start() + index);
    }

    @Override public @NotNull Inventory getInventory() { return inventory; }
}
