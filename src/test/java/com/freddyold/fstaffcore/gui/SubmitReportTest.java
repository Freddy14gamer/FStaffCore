package com.freddyold.fstaffcore.gui;

import org.junit.Test;
import java.util.HashSet;
import java.util.List;
import static org.junit.Assert.*;

public class SubmitReportTest {
    @Test public void everyCategoryHasAnIndependentButtonAwayFromSubmit() {
        var slots = new HashSet<>(List.of(4, SubmitReportGUI.BACK, SubmitReportGUI.CLOSE,
                SubmitReportGUI.SEND, SubmitReportGUI.CUSTOM));
        assertEquals(5, slots.size());
        for (var cat : SubmitReportGUI.Category.values()) {
            assertTrue(slots.add(cat.slot));
            assertTrue(GuiPage.index(cat.slot) >= 0);
        }
        assertEquals(6, SubmitReportGUI.Category.values().length);
    }
}
