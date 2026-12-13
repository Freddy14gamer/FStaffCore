package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.RegistryTestBase;
import com.freddyold.fstaffcore.util.GuiFrame;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class GuiFrameTest extends RegistryTestBase {
    @Test public void everyEdgeIsVisitedExactlyOnce() {
        for (int rows=2; rows<=6; rows++) {
            int[] path = GuiFrame.perimeter(rows*9);
            assertEquals(18+2*(rows-2), path.length);
            assertEquals(path.length, Arrays.stream(path).distinct().count());
            for (int slot : path) {
                assertTrue(slot>=0 && slot<rows*9);
                assertTrue(slot%9==0 || slot%9==8 || slot<9 || slot>=9*(rows-1));
            }
        }
    }

    @Test public void pulseRestoresColorsAndNeverChangesButtons() {
        var inv=Bukkit.createInventory(null,54);
        inv.setItem(4,new ItemStack(Material.CLOCK));
        GuiFrame.apply(inv,Material.BLACK_STAINED_GLASS_PANE);
        for (int slot : GuiFrame.perimeter(54)) {
            Material before=inv.getItem(slot).getType();
            GuiFrame.paint(inv,slot,Material.LIME_STAINED_GLASS_PANE);
            assertEquals(slot==4 ? Material.CLOCK : Material.LIME_STAINED_GLASS_PANE,inv.getItem(slot).getType());
            GuiFrame.paint(inv,slot,null);
            assertEquals(before,inv.getItem(slot).getType());
        }
        assertNull(inv.getItem(22));
    }

    @Test public void refreshKeepsThePulseButUpdatesDifferentFrames() {
        var live=Bukkit.createInventory(null,54);
        var prepared=Bukkit.createInventory(null,54);
        GuiFrame.apply(live,Material.BLACK_STAINED_GLASS_PANE);
        GuiFrame.apply(prepared,Material.BLACK_STAINED_GLASS_PANE);
        GuiFrame.paint(live,1,Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        HistoryGuiLayout.updateChanged(live,prepared);
        assertEquals(Material.LIGHT_BLUE_STAINED_GLASS_PANE,live.getItem(1).getType());
        prepared.clear();
        GuiFrame.apply(prepared,Material.BLUE_STAINED_GLASS_PANE);
        HistoryGuiLayout.updateChanged(live,prepared);
        assertEquals(Material.BLUE_STAINED_GLASS_PANE,live.getItem(1).getType());
    }

    @Test public void permissionHelpUsesSeparateLoreLines() {
        var card=com.freddyold.fstaffcore.util.ItemBuilder.of(Material.PAPER,"Test","One<newline>Two","3\n4");
        assertEquals(4,card.lore().size());
    }

    @Test public void footerDoesNotFillInspectedSlots() {
        var inv=Bukkit.createInventory(null,54);
        inv.setItem(45,new ItemStack(Material.ARROW));
        inv.setItem(53,new ItemStack(Material.BARRIER));
        GuiFrame.footer(inv);
        for (int slot=0;slot<45;slot++) assertNull(inv.getItem(slot));
        assertEquals(Material.ARROW,inv.getItem(45).getType());
        assertEquals(Material.BARRIER,inv.getItem(53).getType());
        assertTrue(GuiFrame.isDecoration(inv.getItem(47)));
    }
}
