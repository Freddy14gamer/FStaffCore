package com.freddyold.fstaffcore.gui;

import org.bukkit.event.inventory.InventoryType;

/** El inventario personal cambia de tipo en creativo, pero no es otra pantalla. */
public final class GuiChatReturn {
    private GuiChatReturn() { }

    public static boolean isPersonalInventory(InventoryType type) {
        return type == InventoryType.CRAFTING || type == InventoryType.CREATIVE;
    }
}
