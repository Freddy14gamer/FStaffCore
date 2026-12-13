package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** Conserva el punto de entrada que usan los comandos y otros paneles. */
public final class PlayerHistoryGUI {
    private PlayerHistoryGUI() { }
    public static void open(FStaffCore plugin, Player staff, OfflinePlayer target) {
        UnifiedHistoryGUI.open(plugin, staff, target);
    }
}
