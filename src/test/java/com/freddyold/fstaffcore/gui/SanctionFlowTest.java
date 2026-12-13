package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.gui.SanctionGUIHolder.Stage;
import com.freddyold.fstaffcore.sanctions.PendingSanction;
import com.freddyold.fstaffcore.sanctions.SanctionType;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.junit.Test;

import static org.junit.Assert.*;

public class SanctionFlowTest {
    private PendingSanction draft() {
        return new PendingSanction(UUID.randomUUID(), "Staff", UUID.randomUUID(), "Target");
    }

    @Test public void progressSkipsDurationOnlyForKicks() {
        var draft = draft();
        assertEquals(5, SanctionFlow.steps(draft).size());
        draft.type(SanctionType.KICK);
        assertEquals(List.of(Stage.TYPE, Stage.REASON, Stage.ANNOUNCE, Stage.CONFIRM), SanctionFlow.steps(draft));
        draft.type(SanctionType.MUTE);
        assertEquals(Stage.DURATION, SanctionFlow.steps(draft).get(1));
        draft.type(SanctionType.BAN);
        assertEquals(Stage.DURATION, SanctionFlow.steps(draft).get(1));
    }

    @Test public void progressAndSubmissionDoNotShareSlotsWithOtherControls() {
        var reserved = new HashSet<>(List.of(0, 4, 7, 8));
        for (var stage : Stage.values()) {
            int slot = SanctionFlow.slot(stage);
            assertTrue(slot >= 0 && slot < 9);
            assertTrue(reserved.add(slot));
        }
        assertTrue(SanctionFlow.CONTINUE != SanctionFlow.SUBMIT);
        assertTrue(GuiPage.index(SanctionFlow.SUBMIT) >= 0);
    }

    @Test public void selectingAnotherActionClearsObsoleteDetails() {
        var draft = draft();
        SanctionFlow.type(draft, SanctionType.BAN, "192.0.2.3");
        draft.permanent(true);
        draft.announce(true);
        draft.reason("Private", "Public");
        SanctionFlow.type(draft, SanctionType.KICK, null);
        assertFalse(draft.isIpBan());
        assertFalse(draft.permanent());
        assertFalse(draft.announce());
        assertNull(draft.reasonInternal());
        assertNull(draft.reasonPublic());
    }

    @Test public void unchangedActionKeepsThePreviousSelection() {
        var draft = draft();
        SanctionFlow.type(draft, SanctionType.MUTE, null);
        draft.duration("1m", 60000);
        draft.reason("Private", "Public");
        SanctionFlow.type(draft, SanctionType.MUTE, null);
        assertEquals("1m", draft.durationLabel());
        assertEquals(60000L, draft.durationMillis());
        assertEquals("Private", draft.reasonInternal());
    }

    @Test public void reviewTracksBothReasonsAnnouncementAndApprovalPolicy() {
        var draft = draft();
        SanctionFlow.type(draft, SanctionType.BAN, "192.0.2.4");
        draft.permanent(true);
        draft.reason("Internal", "Public");
        var original = SanctionFlow.Review.of(draft, true);
        assertFalse(original.equals(SanctionFlow.Review.of(draft, false)));
        draft.reason("Internal", "Other");
        assertFalse(original.equals(SanctionFlow.Review.of(draft, true)));
        draft.reason("Different", "Public");
        assertFalse(original.equals(SanctionFlow.Review.of(draft, true)));
        draft.reason("Internal", "Public");
        draft.announce(true);
        assertFalse(original.equals(SanctionFlow.Review.of(draft, true)));
    }

    @Test public void pageReturnRestoresOnlyTheRequestedStageAndDropsReview() {
        var h = new SanctionGUIHolder(Stage.DURATION, null);
        h.page = 2;
        h.moveTo(Stage.REASON);
        assertEquals(0, h.page);
        h.page = 1;
        h.moveTo(Stage.CONFIRM);
        h.review = SanctionFlow.Review.of(draft(), false);
        h.moveTo(Stage.DURATION);
        assertEquals(2, h.page);
        assertNull(h.review);
        h.moveTo(Stage.REASON);
        assertEquals(1, h.page);
    }

    @Test public void missingOrInvalidReasonsAreNotSelectable() {
        assertFalse(SanctionFlow.validReason(null, "Public"));
        assertFalse(SanctionFlow.validReason("Private", "   "));
        assertFalse(SanctionFlow.validReason("A".repeat(257), "Public"));
        assertFalse(SanctionFlow.validReason("Private", "B".repeat(257)));
        assertTrue(SanctionFlow.validReason("A".repeat(256), "B".repeat(256)));
    }

    @Test public void utcPreviewRejectsOverflowAndCrossesMidnight() {
        assertFalse(DurationPreview.valid(System.currentTimeMillis(), Long.MAX_VALUE));
        assertFalse(DurationPreview.valid(1, 0));
        assertTrue(DurationPreview.valid(1, Long.MAX_VALUE - 1));
        assertEquals("1970-01-02 00:01", DurationPreview.estimate(86340000L, 120000L));
    }
}
