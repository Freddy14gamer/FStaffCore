package com.freddyold.fstaffcore.gui;

import org.bukkit.event.inventory.InventoryType;
import org.junit.Test;
import static org.junit.Assert.*;

/** Volver del chat no depende de si el staff usa creativo o supervivencia. */
public class GuiChatReturnTest {
    @Test public void personalCraftingAndCreativeInventoriesAllowTheReply() {
        assertTrue(GuiChatReturn.isPersonalInventory(InventoryType.CRAFTING));
        assertTrue(GuiChatReturn.isPersonalInventory(InventoryType.CREATIVE));
    }

    @Test public void anotherScreenCannotReceiveTheOldChatReply() {
        for (var type : InventoryType.values()) {
            if (type != InventoryType.CRAFTING && type != InventoryType.CREATIVE)
                assertFalse(type.name(), GuiChatReturn.isPersonalInventory(type));
        }
        assertFalse(GuiChatReturn.isPersonalInventory(null));
    }
}
