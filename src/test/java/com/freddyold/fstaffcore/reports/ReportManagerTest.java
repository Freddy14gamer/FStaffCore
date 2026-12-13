package com.freddyold.fstaffcore.reports;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReportManagerTest {
    private final ReportManager.Gate gate = new ReportManager.Gate();
    private final UUID reporter = UUID.randomUUID();

    @Test public void commandCannotDuplicateAnUnfinishedForm() {
        assertTrue(gate.begin(reporter, 10));
        assertFalse(gate.begin(reporter, 11));
        assertTrue(gate.begin(UUID.randomUUID(), 11));
        assertTrue(gate.finish(reporter, 12, 60, 1));
        assertFalse(gate.finish(reporter, 13, 60, 1));
    }

    @Test public void failedAndRejectedWritesNeverConsumeTheCooldown() {
        for (int id : new int[]{-3,-2,-1,0}) {
            assertTrue(gate.begin(reporter, 0));
            assertTrue(gate.finish(reporter, 1, 60, id));
            assertEquals(0, gate.remaining(reporter, 2));
        }
    }

    @Test public void timerRoundsUpAndStartsWhenStorageConfirms() {
        assertTrue(gate.begin(reporter, 1));
        long saved = TimeUnit.SECONDS.toNanos(25);
        gate.finish(reporter, saved, 60, 42);
        long expires = saved + TimeUnit.SECONDS.toNanos(60);
        assertEquals(60, gate.remaining(reporter, saved + 1));
        assertFalse(gate.begin(reporter, expires - 1));
        assertEquals(1, gate.remaining(reporter, expires - 1));
        assertTrue(gate.begin(reporter, expires));
    }

    @Test public void disabledCooldownStillProtectsConcurrentWrites() {
        assertTrue(gate.begin(reporter, 10));
        assertFalse(gate.begin(reporter, 10));
        gate.finish(reporter, 10, 0, 12);
        assertTrue(gate.begin(reporter, 10));
    }

    @Test public void reasonsAreBoundedAndSingleLine() {
        assertNull(ReportManager.normalize(null));
        assertNull(ReportManager.normalize("  \t\u00a0"));
        assertNull(ReportManager.normalize("§4forged"));
        assertNull(ReportManager.normalize("\u202eabc"));
        assertNull(ReportManager.normalize("A".repeat(257)));
        assertEquals("A".repeat(256), ReportManager.normalize("A".repeat(256)));
        assertEquals("hecho en chat", ReportManager.normalize("  hecho\t en\nchat "));
    }
}
