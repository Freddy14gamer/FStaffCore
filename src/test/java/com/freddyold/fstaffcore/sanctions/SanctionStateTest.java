package com.freddyold.fstaffcore.sanctions;

import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

/** Cubre repeticion de confirmaciones y cambios durante consultas pendientes. */
public class SanctionStateTest {
    @Test public void draftCanBeSubmittedOnceAndSnapshotIsIndependent() {
        var draft = new PendingSanction(UUID.randomUUID(), "Staff", UUID.randomUUID(), "Target");
        draft.reason("Original", "Public"); draft.type(SanctionType.BAN); draft.permanent(true);
        assertTrue(draft.claimSubmission()); assertFalse(draft.claimSubmission());
        var copy = draft.snapshot(); draft.reason("Changed", "Changed");
        assertEquals("Original", copy.reasonInternal()); assertEquals("Public", copy.reasonPublic());
        assertEquals(draft.staffUuid(), copy.staffUuid()); assertEquals(SanctionType.BAN, copy.type());
    }
    @Test public void sameScopeChangesInvalidatePendingQueryButOtherScopesDoNot() {
        var guard = new SanctionRevisionGuard();
        try (var watch = guard.watch("BAN:NAME:target")) {
            guard.changed("BAN:IP:192.0.2.1"); assertTrue(watch.unchanged());
            guard.changed("BAN:NAME:target"); assertFalse(watch.unchanged());
            watch.checkpoint(); assertTrue(watch.unchanged());
        }
        try (var next = guard.watch("BAN:NAME:target")) { assertTrue(next.unchanged()); }
    }
    @Test public void concurrentWatchersCannotApproveTheSameOldState() {
        var guard = new SanctionRevisionGuard();
        try (var first = guard.watch("MUTE:target"); var second = guard.watch("MUTE:target")) {
            guard.changed("MUTE:target"); first.checkpoint();
            assertTrue(first.unchanged()); assertFalse(second.unchanged());
        }
    }
    @Test public void permanentMuteReplacementGetsANewIdentityAndCanBeRestored() {
        var mutes = new MuteManager(); UUID target = UUID.randomUUID();
        long first = mutes.mute(target, null); long second = mutes.mute(target, null);
        assertTrue(second > first); assertEquals(second, mutes.token(target));
        mutes.unmute(target); assertFalse(mutes.isMuted(target));
        mutes.restore(target, null, second); assertTrue(mutes.isMuted(target)); assertEquals(second, mutes.token(target));
        assertTrue(mutes.mute(target, null) > second);
    }
}
