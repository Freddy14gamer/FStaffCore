package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.storage.HistoryEntry;
import org.junit.Test;
import java.util.HashSet;

import static org.junit.Assert.*;

public class HistoryNavigationTest {
    @Test public void tabsFitBesideTheProfileAndFilter() {
        var tabs = HistoryNavigation.TABS;
        assertEquals(1 + HistoryEntry.Kind.values().length, tabs.size());
        assertEquals(tabs.size(), new HashSet<>(tabs).size());
        for (int slot : tabs) assertTrue(slot >= 0 && slot < 8 && slot != 4);
    }

    @Test public void detailNavigationReachesEveryRecordAndStopsAtBoundaries() {
        int total = 63;
        for (int i = 0; i < total; i++) {
            int slot = HistoryNavigation.slotOf(i);
            assertEquals(i, HistoryNavigation.absolute(HistoryNavigation.pageOf(i), slot));
            assertEquals(i - 1, HistoryNavigation.neighbor(48, i, total));
            assertEquals(i + 1 < total ? i + 1 : -1, HistoryNavigation.neighbor(50, i, total));
        }
        assertEquals(10, HistoryNavigation.slotOf(28));
        assertEquals(43, HistoryNavigation.slotOf(27));
        assertEquals(-1, HistoryNavigation.neighbor(49, 1, 4));
        assertEquals(-1, HistoryNavigation.neighbor(50, 0, 0));
        assertEquals(-1, HistoryNavigation.absolute(2, 49));
    }

    @Test public void onlyVisiblePageArrowsChangeThePage() {
        assertEquals(0, HistoryNavigation.destination(47, 3, 6));
        assertEquals(5, HistoryNavigation.destination(51, 3, 6));
        assertEquals(2, HistoryNavigation.destination(48, 3, 6));
        assertEquals(4, HistoryNavigation.destination(50, 3, 6));
        assertEquals(1, HistoryNavigation.destination(47, 1, 6));
        assertEquals(4, HistoryNavigation.destination(51, 4, 6));
        for (int slot = 45; slot <= 53; slot++) assertEquals(0, HistoryNavigation.destination(slot, 0, 1));
    }

    @Test public void listPreviewsDoNotSplitUnicodeOrInventAReason() {
        assertEquals("😃".repeat(24) + "…", HistoryPresentation.preview("😃".repeat(25), 24));
        assertEquals("-", HistoryPresentation.preview(null, 24));
        assertEquals("test example", HistoryPresentation.preview("test\nexample", 24));
    }
}
