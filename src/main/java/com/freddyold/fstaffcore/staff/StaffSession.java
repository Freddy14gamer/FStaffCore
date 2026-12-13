package com.freddyold.fstaffcore.staff;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * Snapshot of a player's state right before entering staff mode, so it can
 * be restored exactly when they leave.
 */
public record StaffSession(
        UUID playerId,
        ItemStack[] savedInventory,
        ItemStack[] savedArmor,
        GameMode savedGameMode,
        Location savedLocation,
        long enteredAtMillis
) {
}
