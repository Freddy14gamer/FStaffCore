package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.storage.HistoryEntry;
import org.junit.Test;

import java.util.List;
import java.util.Set;

import static com.freddyold.fstaffcore.gui.UnifiedHistoryHolder.Period.*;
import static org.junit.Assert.*;

public class HistoryReviewControlsTest {
    @Test public void periodCyclesAndResetPreservesOrderPreference() {
        assertEquals(List.of(DAY, WEEK, MONTH, ALL), List.of(ALL.next(), DAY.next(), WEEK.next(), MONTH.next()));
        var holder = new UnifiedHistoryHolder(null, null, false, null);
        assertFalse(holder.filtered());
        long now = 2_800_000_000L, day = 86_400_000L;
        assertEquals(Long.MIN_VALUE, holder.queryFilter(now).createdFrom());
        holder.period = DAY;
        assertEquals(now - day, holder.queryFilter(now).createdFrom());
        holder.period = WEEK;
        assertEquals(now - 7 * day, holder.queryFilter(now).createdFrom());
        holder.period = MONTH;
        holder.activeOnly = holder.oldestFirst = true;
        assertEquals(now - 30 * day, holder.queryFilter(now).createdFrom());
        assertEquals(now, holder.queryFilter(now).now());
        assertTrue(holder.queryFilter(now).activeOnly());
        holder.page = holder.reasonPage = 2;
        holder.category = HistoryEntry.Kind.KICK;
        holder.reason = "some reason";
        holder.resetFilters();
        assertFalse(holder.filtered());
        assertTrue(holder.queryFilter(now).oldestFirst());
        assertEquals(0, holder.page);
        assertEquals(0, holder.reasonPage);
    }

    @Test public void jumpSyntaxIsExplicitAndCannotTruncateOrGuessIDs() {
        var expected = new UnifiedHistoryHolder.EntryKey(HistoryEntry.Kind.BAN, 12);
        assertEquals(expected, UnifiedHistoryHolder.EntryKey.parse(" ban-12 "));
        assertEquals(new UnifiedHistoryHolder.EntryKey(HistoryEntry.Kind.MUTE, Long.MAX_VALUE),
                UnifiedHistoryHolder.EntryKey.parse("MUTE-" + Long.MAX_VALUE));
        for (String bad : List.of("12", "BAN-012", "BAN-0", "BAN--12", "MUTE-2 3", "KICK-+1",
                "BAN-9223372036854775808", "NOT-1", "cancelar", "BAN-１２")) {
            assertNull(bad, UnifiedHistoryHolder.EntryKey.parse(bad));
        }
        assertNull(UnifiedHistoryHolder.EntryKey.parse(null));
        assertEquals(-1, HistoryNavigation.neighbor(48, -1, 8));
        assertEquals(-1, HistoryNavigation.neighbor(50, -1, 8));
    }

    @Test public void newControlsDoNotOverlapVisibleDataOrExistingNavigation() {
        var slots = Set.of(UnifiedHistoryGUI.SUMMARY, UnifiedHistoryGUI.ACTIVE, UnifiedHistoryGUI.SORT,
                UnifiedHistoryGUI.PERIOD, UnifiedHistoryGUI.JUMP);
        for (int slot : slots) {
            assertFalse(HistoryNavigation.TABS.contains(slot));
            assertFalse(Set.of(4, 8, 45, 47, 48, 49, 50, 51, 53).contains(slot));
            assertEquals(-1, GuiPage.index(slot));
        }
    }
}
