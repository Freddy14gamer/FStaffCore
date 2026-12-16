package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.storage.HistoryEntry;
import com.freddyold.fstaffcore.storage.HistoryRepository;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Los filtros y las acciones pertenecen solo al staff que abrio esta vista. */
final class UnifiedHistoryHolder implements FStaffGuiHolder {
    enum Stage { LIST, FILTER, DETAIL, CONFIRM }
    enum Period {
        ALL(0, "period-all"), DAY(1, "period-day"), WEEK(7, "period-week"), MONTH(30, "period-month");

        final int days;
        final String key;
        Period(int days, String key) { this.days = days; this.key = key; }
        Period next() { return values()[(ordinal() + 1) % values().length]; }
        long from(long now) { return days == 0 ? Long.MIN_VALUE : now - 86_400_000L * days; }
    }

    record EntryKey(HistoryEntry.Kind kind, long id) {
        static EntryKey parse(String input) {
            if (input == null) return null;
            String key = input.strip().toUpperCase(Locale.ROOT);
            if (key.length() > 24 || !key.matches("(BAN|MUTE|KICK|NOTE)-[1-9][0-9]*")) return null;
            int split = key.indexOf('-');
            try {
                return new EntryKey(HistoryEntry.Kind.valueOf(key.substring(0, split)), Long.parseLong(key.substring(split + 1)));
            } catch (IllegalArgumentException invalid) {
                return null;
            }
        }
    }

    final Player viewer;
    final OfflinePlayer target;
    final boolean readOnly;
    final Runnable returnToReports;
    Inventory inventory;
    Stage stage = Stage.LIST;
    HistoryEntry.Kind category;
    Period period = Period.ALL;
    String reason, actionReason;
    int page, pages = 1, reasonPage, reasonPages = 1, revision;
    boolean busy, revoke, failed, actionsVisible;
    boolean activeOnly, oldestFirst;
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
    boolean filtered() { return category != null || reason != null || activeOnly || period != Period.ALL; }

    void resetFilters() {
        chooseCategory(null);
        period = Period.ALL;
        activeOnly = false;
    }

    void newFilter() { page = reasonPage = 0; }

    HistoryRepository.Filter queryFilter(long now) {
        return new HistoryRepository.Filter(period.from(now), now, activeOnly, oldestFirst);
    }

    void chooseCategory(HistoryEntry.Kind choice) {
        category = choice;
        reason = null;
        page = reasonPage = 0;
    }

    void select(int index) {
        select(entries.get(HistoryNavigation.slotOf(index)), index);
    }

    void select(HistoryEntry entry, int index) {
        selectedIndex = index;
        selected = entry;
        actionReason = null;
        actionsVisible = false;
        stage = Stage.DETAIL;
    }

    @Override public @NotNull Inventory getInventory() { return inventory; }
}
