package com.freddyold.fstaffcore.gui;

import org.junit.Test;
import java.util.HashSet;
import static org.junit.Assert.*;

/** La navegacion no acepta paginas vacias fuera del rango ni usa slots reservados. */
public class GuiPageTest {
    @Test public void invalidPagesAreClampedWithoutLosingLastItem() {
        assertEquals(new GuiPage(0, 1, 0, 0), GuiPage.of(0, -10));
        assertEquals(new GuiPage(0, 1, 0, 28), GuiPage.of(28, 99));
        assertEquals(new GuiPage(1, 2, 28, 29), GuiPage.of(29, 99));
        assertEquals(new GuiPage(2, 3, 56, 64), GuiPage.of(64, 2));
        assertEquals(0, GuiPage.of(64, -1).page());
    }
    @Test public void interiorMappingNeverCollidesWithFrameOrNavigation() {
        var slots = new HashSet<Integer>();
        for (int i = 0; i < 28; i++) {
            int slot = GuiPage.slot(i); assertTrue(slots.add(slot)); assertEquals(i, GuiPage.index(slot));
        }
        assertEquals(-1, GuiPage.index(4)); assertEquals(-1, GuiPage.index(45));
        assertEquals(-1, GuiPage.index(53)); assertEquals(-1, GuiPage.index(-1));
    }
    @Test public void hugeTotalsDoNotOverflowPageCount() {
        var page = GuiPage.of(Integer.MAX_VALUE, Integer.MAX_VALUE);
        assertTrue(page.pages() > 0); assertEquals(Integer.MAX_VALUE, page.end());
        assertTrue(page.start() <= page.end());
    }
}
