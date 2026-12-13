package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.HistoryEntry;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** Conserva la API antigua de solo lectura con la consulta paginada y traducida. */
public final class NotesHistoryGUI {
    private NotesHistoryGUI() { }

    public static void open(FStaffCore plugin, Player staff, OfflinePlayer target) {
        open(plugin, staff, target, 0);
    }

    static void open(FStaffCore plugin, Player staff, OfflinePlayer target, int page) {
        UnifiedHistoryGUI.openReadOnly(plugin, staff, target, HistoryEntry.Kind.NOTE, page);
    }
}
