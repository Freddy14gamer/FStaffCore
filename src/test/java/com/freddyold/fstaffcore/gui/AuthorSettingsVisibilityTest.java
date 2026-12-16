package com.freddyold.fstaffcore.gui;

import org.junit.Test;
import static org.junit.Assert.*;

public class AuthorSettingsVisibilityTest {
    @Test public void authorSettingsStayOutOfBroadSearchButAreAvailableToAdministrators() {
        String key = "easter-egg.freddyold-enabled";
        assertFalse(ConfigGUI.visibleOnOrdinaryLists(key, false, ""));
        assertFalse(ConfigGUI.visibleOnOrdinaryLists(key, false, "freddyold"));
        assertTrue(ConfigGUI.visibleOnOrdinaryLists(key, false, key));
        assertTrue(ConfigGUI.visibleOnOrdinaryLists(key, true, ""));
        assertTrue(ConfigGUI.visibleOnOrdinaryLists("freeze.disconnect-ban.enabled", false, ""));
        assertEquals("author-advanced", ConfigTopic.topics(ConfigCategory.EASTER_EGG, "").get(0).key());
    }
}
