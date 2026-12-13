package com.freddyold.fstaffcore.util;

import org.bukkit.entity.Player;

/** Comprueba el permiso actual, no el que habia al abrir el menu. */
public final class StaffAuthorization {
    private StaffAuthorization() { }

    public static boolean canView(Player player, String permission) {
        return sameSession(player) && player.hasPermission(permission);
    }

    public static boolean sameSession(Player player) {
        return player != null && player.isOnline() && player.getServer().getPlayer(player.getUniqueId()) == player;
    }

    public static boolean canExecute(Player player, String permission) {
        return canView(player, permission) && !player.hasPermission("fstaffmode.trainee");
    }
}
