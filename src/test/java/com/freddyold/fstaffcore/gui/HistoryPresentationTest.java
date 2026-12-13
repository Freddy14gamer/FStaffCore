package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.storage.HistoryEntry;
import org.junit.Test;
import static org.junit.Assert.*;

/** Comprueba que una fecha futura no vuelva a presentar un mute revocado como activo. */
public class HistoryPresentationTest {
    private HistoryEntry entry(HistoryEntry.Kind kind, boolean active, String liftedBy, long expiry, long token) {
        return new HistoryEntry(1, kind, "uuid", "Target", "Staff", "Reason", expiry == 0 ? null : "1h", 1000,
                active, liftedBy, "Lift reason", active ? 0 : 2000, "NAME", "target", token, expiry, "FStaffCore:token");
    }
    @Test public void aRevokedMuteHasScheduledExpiryAndNoRemainingTime() {
        var mute = entry(HistoryEntry.Kind.MUTE, false, "Freddyold", 3600000, 1);
        assertEquals("revoked", HistoryPresentation.state(mute, 3000));
        assertEquals("expiry-cancelled", HistoryPresentation.expiryKey("revoked"));
        assertNull(HistoryPresentation.remaining(mute, 3000));
    }
    @Test public void completedActiveRowsAndNaturallyEndedRowsAreExpired() {
        assertEquals("expired", HistoryPresentation.state(entry(HistoryEntry.Kind.BAN, true, null, 3000, 1), 3000));
        assertEquals("expired", HistoryPresentation.state(entry(HistoryEntry.Kind.MUTE, false, null, 3000, 1), 4000));
        assertEquals("expiry-ended", HistoryPresentation.expiryKey("expired"));
    }
    @Test public void permanentAndLegacyEntriesDoNotInventRemainingTime() {
        var permanent = entry(HistoryEntry.Kind.MUTE, true, null, 0, 1);
        assertEquals("active", HistoryPresentation.state(permanent, 3000));
        assertNull(HistoryPresentation.remaining(permanent, 3000));
        var legacy = entry(HistoryEntry.Kind.BAN, true, null, 3600000, 0);
        assertEquals("legacy", HistoryPresentation.state(legacy, 3000));
        assertNull(HistoryPresentation.remaining(legacy, 3000));
        assertEquals("recorded", HistoryPresentation.state(entry(HistoryEntry.Kind.NOTE, false, null, 0, 0), 3000));
        assertEquals("recorded", HistoryPresentation.state(entry(HistoryEntry.Kind.KICK, false, null, 0, 0), 3000));
    }
    @Test public void remainingTimeRoundsUpAndStopsAtExpiry() {
        var mute = entry(HistoryEntry.Kind.MUTE, true, null, 90061001, 1);
        assertEquals("1d 1h 1m 1s", HistoryPresentation.remaining(mute, 1));
        assertEquals("1s", HistoryPresentation.remaining(mute, 90061000));
        assertNull(HistoryPresentation.remaining(mute, 90061001));
    }
    @Test public void wrappingKeepsUnicodeAndLeavesTagsAsLiteralData() {
        String value = "😀".repeat(30) + " <red>literal</red>";
        var lines = HistoryPresentation.wrap(value, 24);
        assertEquals(value.replace(" ", ""), String.join("", lines).replace(" ", ""));
        assertTrue(lines.stream().allMatch(line -> line.codePointCount(0, line.length()) <= 24));
        assertEquals(java.util.List.of("-"), HistoryPresentation.wrap("\u0000", 48));
    }
    @Test public void extremeWidthsAndLargeTextStayBoundedWithoutChangingTheInput() {
        String original = "x".repeat(10000);
        var lines = HistoryPresentation.wrap(original, Integer.MIN_VALUE);
        assertEquals(8, lines.size()); assertTrue(lines.get(7).endsWith("..."));
        assertEquals(10000, original.length());
        assertTrue(HistoryPresentation.wrap(original, Integer.MAX_VALUE).stream().allMatch(line -> line.length() <= 99));
    }
}
