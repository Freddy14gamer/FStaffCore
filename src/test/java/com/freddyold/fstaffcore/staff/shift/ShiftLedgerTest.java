package com.freddyold.fstaffcore.staff.shift;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

public final class ShiftLedgerTest {
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();
    private final Object aliceSession = new Object();
    private final Object bobSession = new Object();
    private long nanos;
    private final ShiftLedger ledger = new ShiftLedger(() -> nanos);
    private final List<UUID> reminders = new ArrayList<>();

    private void tick(int minutes) {
        nanos += TimeUnit.MINUTES.toNanos(minutes);
        ledger.pulse((id, session) -> (id.equals(alice) && session == aliceSession)
                || (id.equals(bob) && session == bobSession), reminders::add);
    }

    @Test public void observationOnlyDoesNotCreateStateAndElapsedHandlesClockChange() {
        assertNull(ledger.get(alice, aliceSession));
        assertTrue(ledger.isEmpty());
        assertEquals("27:02:03", ShiftLedger.elapsed(10L, 10L + (27 * 3600 + 123) * 1000L));
        assertEquals("0:00:00", ShiftLedger.elapsed(10L, 9L));
    }

    @Test public void breakStartsOffAndUsesExplicitBoundedOptIn() {
        var entry = ledger.getOrCreate(alice, aliceSession);
        assertFalse(entry.hasReminder());
        assertFalse(entry.schedule(4));
        assertFalse(entry.schedule(121));
        assertFalse(entry.hasReminder());
        tick(200);
        assertTrue(reminders.isEmpty());
        assertTrue(entry.schedule(120));
        assertFalse(entry.schedule(-5));
        assertEquals(120, entry.remainingMinutes());
        tick(119);
        assertTrue(reminders.isEmpty());
        tick(1);
        assertEquals(List.of(alice), reminders);
        tick(100);
        assertEquals(List.of(alice), reminders);
    }

    @Test public void snoozeRequiresDeliveredReminderAndRearmsExactlyFiveMinutes() {
        var entry = ledger.getOrCreate(alice, aliceSession);
        assertFalse(entry.snooze());
        assertTrue(entry.schedule(5));
        assertFalse(entry.snooze());
        tick(5);
        assertEquals(List.of(alice), reminders);
        assertTrue(entry.snooze());
        assertEquals(5, entry.remainingMinutes());
        tick(4);
        assertEquals(List.of(alice), reminders);
        tick(1);
        assertEquals(List.of(alice, alice), reminders);
        entry.disableReminder();
        assertFalse(entry.snooze());
        tick(120);
        assertEquals(List.of(alice, alice), reminders);
    }

    @Test public void checklistIsExplicitIdempotentAndIsolatedByPlayerAndSession() {
        var a = ledger.getOrCreate(alice, aliceSession);
        var b = ledger.getOrCreate(bob, bobSession);
        a.setCompleted(ShiftChecklist.INBOX, true);
        a.setCompleted(ShiftChecklist.INBOX, true);
        assertEquals(1, a.completedCount());
        assertFalse(b.isCompleted(ShiftChecklist.INBOX));
        a.setCompleted(ShiftChecklist.INBOX, false);
        assertEquals(0, a.completedCount());
        a.setCompleted(ShiftChecklist.HANDOFF, true);
        var laterSession = new Object();
        assertEquals(0, ledger.getOrCreate(alice, laterSession).completedCount());
        assertFalse(ShiftChecklist.parse("sensitive personal note").isPresent());
        assertEquals(ShiftChecklist.FOLLOWUP, ShiftChecklist.parse("FOLLOWUP").orElseThrow());
    }

    @Test public void losingAuthorizationDropsStateBeforeAnyReminder() {
        var entry = ledger.getOrCreate(alice, aliceSession);
        entry.schedule(5);
        entry.setCompleted(ShiftChecklist.INBOX, true);
        nanos += TimeUnit.MINUTES.toNanos(6);
        ledger.pulse((ignored, session) -> false, reminders::add);
        assertTrue(reminders.isEmpty());
        assertTrue(ledger.isEmpty());
        assertEquals(0, ledger.getOrCreate(alice, aliceSession).completedCount());
    }

    @Test public void quitAndPluginDisableClearEvenIfOldStaffSessionRemains() {
        var entry = ledger.getOrCreate(alice, aliceSession);
        entry.schedule(5);
        ledger.getOrCreate(bob, bobSession).schedule(6);
        ledger.forget(alice);
        tick(5);
        assertTrue(reminders.isEmpty());
        assertNull(ledger.get(alice, aliceSession));
        assertNotNull(ledger.get(bob, bobSession));
        ledger.clear();
        tick(1);
        assertTrue(reminders.isEmpty());
        assertTrue(ledger.isEmpty());
    }

    @Test public void newSessionCannotInheritOldBreakOrChecklist() {
        var entry = ledger.getOrCreate(alice, aliceSession);
        entry.schedule(5);
        entry.setCompleted(ShiftChecklist.HANDOFF, true);
        var next = new Object();
        assertNull(ledger.get(alice, next));
        tick(5);
        assertTrue(reminders.isEmpty());
        var replacement = ledger.getOrCreate(alice, next);
        assertFalse(replacement.hasReminder());
        assertEquals(0, replacement.completedCount());
    }

    @Test public void monotonicCounterWrapDoesNotTriggerEarly() {
        nanos = Long.MAX_VALUE - TimeUnit.MINUTES.toNanos(3);
        ledger.getOrCreate(alice, aliceSession).schedule(5);
        tick(4);
        assertTrue(reminders.isEmpty());
        tick(1);
        assertEquals(List.of(alice), reminders);
    }
}
