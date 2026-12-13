package com.freddyold.fstaffcore.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Clones any inventory's contents into a fresh, disconnected copy so a
 * player can look at it without ever touching (or triggering the open
 * animation/sound of) the real thing. Used for the "silent peek" while
 * vanished - see VanishContainerPeekListener.
 */
public final class ReadOnlyContainerGUI {

    private ReadOnlyContainerGUI() {
    }

    public static void open(org.bukkit.entity.Player viewer, Inventory source, Component title) {
        ReadOnlyContainerGUIHolder holder = new ReadOnlyContainerGUIHolder(viewer);
        Inventory clone = Bukkit.createInventory(holder, roundedSize(source.getSize()), title);
        holder.setInventory(clone);

        ItemStack[] contents = source.getContents();
        for (int i = 0; i < contents.length && i < clone.getSize(); i++) {
            if (contents[i] != null) {
                clone.setItem(i, contents[i].clone());
            }
        }

        // Deliberately no GuiFrame border here: this is meant to be a
        // faithful mirror of the real container, not a curated menu -
        // decorative panes made it look like a broken/fake inventory
        // instead of "here's exactly what's inside".
        viewer.openInventory(clone);
    }

    /** Chest-type inventories must be a multiple of 9 between 9 and 54. */
    private static int roundedSize(int size) {
        int rounded = ((size + 8) / 9) * 9;
        return Math.max(9, Math.min(54, rounded));
    }
}
