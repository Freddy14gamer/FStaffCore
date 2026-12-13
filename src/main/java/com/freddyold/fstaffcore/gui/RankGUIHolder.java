package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.ranks.RankEditPolicy;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Guarda identidades y valores visibles, no posiciones de una lista que puede cambiar. */
public final class RankGUIHolder implements FStaffGuiHolder {
    public enum Stage { LIST, EDIT, PERMISSIONS, PERMISSION_PICKER, FILTER, CONFIRM }
    enum Action { DELETE, PERMISSION, ASSIGN_RANK, ASSIGN_PERMISSION }
    Stage stage, returnStage;
    final Player staff;
    String rankName, search = "", node, targetName, expectedPrefix;
    int page, pages = 1, expectedWeight;
    boolean sensitiveOnly;
    private int listPage;
    private String listSearch = "";

    void enterRank(String name, boolean created) {
        listPage = page;
        listSearch = search;
        rankName = name;
        newlyCreated = created;
        page = 0;
        search = "";
        sensitiveOnly = false;
        filter = RankEditPolicy.Category.ALL;
        stage = Stage.EDIT;
    }

    void returnToList() {
        rankName = null;
        newlyCreated = false;
        page = listPage;
        search = listSearch;
        sensitiveOnly = false;
        stage = Stage.LIST;
    }
    boolean expectedAssigned, busy, newlyCreated, lastOperationFailed;
    long lastClick, inputToken, operation;
    List<String> expectedPermissions = List.of();
    UUID targetUuid;
    Long duration;
    Action action;
    RankEditPolicy.Category filter = RankEditPolicy.Category.ALL;
    final Map<Integer, String> entries = new HashMap<>();
    final Map<Integer, Boolean> permissionValues = new HashMap<>();
    final Map<Integer, RankEditPolicy.Category> categories = new HashMap<>();
    Inventory inventory;

    public RankGUIHolder(Stage stage, Player staff, String rankName) { this.stage = stage; this.staff = staff; this.rankName = rankName; }
    public Stage stage() { return stage; }
    public Player staff() { return staff; }
    public String rankName() { return rankName; }
    void setInventory(Inventory inventory) { this.inventory = inventory; }
    @Override public @NotNull Inventory getInventory() { return inventory; }
}
