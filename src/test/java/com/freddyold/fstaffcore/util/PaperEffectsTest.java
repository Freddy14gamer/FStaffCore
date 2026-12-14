package com.freddyold.fstaffcore.util;
import org.bukkit.Sound;
import org.junit.Test;
import static org.junit.Assert.*;

public class PaperEffectsTest {
    @Test public void aliasesWorkBothWays() {
        assertSame(PaperEffects.particle("WITCH"),PaperEffects.particle("SPELL_WITCH"));
        assertSame(PaperEffects.particle("TOTEM_OF_UNDYING"),PaperEffects.particle("TOTEM"));
    }
    @Test public void soundSelectionUsesAvailableFields() {
        assertTrue(PaperEffects.sounds().contains("UI_BUTTON_CLICK"));
        assertSame(Sound.UI_BUTTON_CLICK,PaperEffects.sound("UI_BUTTON_CLICK"));
    }
}
