package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.storage.HistoryEntry;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;
import java.util.HashMap;
import java.util.Map;

/** Los filtros y las acciones pertenecen solo al staff que abrio esta vista. */
final class UnifiedHistoryHolder implements FStaffGuiHolder {
    enum Stage { LIST, FILTER, DETAIL, CONFIRM }
    final Player viewer;
    final OfflinePlayer target;
    final boolean readOnly;
    final Runnable returnToReports;
    Inventory inventory;
    Stage stage = Stage.LIST;
    HistoryEntry.Kind category;
    String reason, actionReason;
    int page, pages = 1, reasonPage, reasonPages = 1, revision;
    boolean busy, revoke, failed, actionsVisible;
    int selectedIndex = -1, pendingIndex = -1;
    long lastClick;
    HistoryEntry selected;
    com.freddyold.fstaffcore.storage.StorageManager.SnapshotRow snapshot;
    int total;
    final Map<Integer, HistoryEntry> entries = new HashMap<>();
    final Map<Integer, String> reasons = new HashMap<>();
    UnifiedHistoryHolder(Player viewer, OfflinePlayer target, boolean readOnly, Runnable returnToReports) {
        this.viewer = viewer;
        this.target = target;
        this.readOnly = readOnly;
        this.returnToReports = returnToReports;
    }
    boolean filtered() { return category != null || reason != null; }

    void chooseCategory(HistoryEntry.Kind choice) {
        category = choice;
        reason = null;
        page = reasonPage = 0;
    }

    void select(int index) {
        selectedIndex = index;
        selected = entries.get(HistoryNavigation.slotOf(index));
        actionReason = null;
        actionsVisible = false;
        stage = Stage.DETAIL;
    }

    @Override public @NotNull Inventory getInventory() { return inventory; }
}
