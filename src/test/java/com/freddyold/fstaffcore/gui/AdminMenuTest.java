package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.config.ConfigControl;
import com.freddyold.fstaffcore.config.ConfigSetting;
import com.freddyold.fstaffcore.ranks.RankEditPolicy;
import org.bukkit.event.inventory.ClickType;
import org.junit.Test;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

public class AdminMenuTest {
    @Test public void modifiedOnlyIgnoresNumericRepresentationAndLockedMetadata() {
        var width = new ConfigSetting("gui.history.lore-line-width", ConfigSetting.Kind.INTEGER, 48);
        assertFalse(ConfigGUI.customized(width, 48L));
        assertTrue(ConfigGUI.customized(width, 64));
        assertFalse(ConfigGUI.customized(new ConfigSetting("config-version", ConfigSetting.Kind.INTEGER, 1), 2));
        var list = new ConfigSetting("freeze.allowed-commands", ConfigSetting.Kind.LIST, List.of("a", "b"));
        assertTrue(ConfigGUI.customized(list, List.of("b", "a")));
    }

    @Test public void accentInsensitiveSearchMatchesSeparatorsButDoesNotSplitUnicode() {
        assertEquals("particulas de menu", AdminMenu.normalized(" <aqua>PARTÍCULAS</aqua>_de-menú "));
        assertEquals("vanish dye on", AdminMenu.normalized("vanish.dye-on"));
        assertEquals("A😀…", AdminMenu.compact("A😀BCD", 3));
    }

    @Test public void globalSearchBackRestoresOriginalBranchEvenAfterRefinement() {
        var h = new ConfigGUIHolder(ConfigGUIHolder.Stage.CATEGORY, null, ConfigCategory.MENUS);
        h.branch = "panel"; h.topic = ConfigTopic.topics(h.category, h.branch).get(0);
        ConfigTopic topic = h.topic;
        h.page = 2; h.modifiedOnly = true;
        h.globalSearch("sonido", true);
        h.globalSearch("idioma", false);
        assertNull(h.category);
        assertEquals(0, h.page);
        assertTrue(h.restoreSearchOrigin());
        assertEquals(ConfigCategory.MENUS, h.category);
        assertSame(topic, h.topic);
        assertEquals("panel", h.branch);
        assertTrue(h.modifiedOnly);
        assertEquals(2, h.page);
        assertFalse(h.restoreSearchOrigin());
    }

    @Test public void selectorSlotsMirrorPanelAndContiguousHotbar() {
        for (String path : List.of("gui.panel.buttons.ranks.slot", "kit.items.freeze.slot")) {
            Set<Integer> used = new HashSet<>();
            for (int index : ConfigControl.positions(path)) {
                int slot = ConfigGUI.positionSlot(path, index);
                assertTrue(used.add(slot));
                if (path.startsWith("kit.")) assertEquals(18 + index, slot);
                else assertEquals(index, slot);
                assertTrue(slot >= 9 && slot < 45);
            }
        }
    }

    @Test public void listChangeNeverShowsTheNextElementAsADeletedOne() {
        assertTrue(ConfigGUI.missingRow(true, -1));
        assertFalse(ConfigGUI.missingRow(false, -1));
        assertTrue(ConfigGUI.missingRow(false, 1));
        assertFalse(ConfigGUI.missingRow(true, 1));
        assertFalse(ConfigGUI.missingRow(false, 0));
        assertFalse(ConfigGUI.missingRow(true, 0));
    }

    @Test public void rankListAndPermissionSearchRemainIndependent() {
        var h = new RankGUIHolder(RankGUIHolder.Stage.LIST, null, null);
        h.search = "mod"; h.page = 3;
        h.enterRank("moderator", false);
        assertEquals("", h.search);
        assertEquals(0, h.page);
        h.search = "freeze"; h.page = 1; h.sensitiveOnly = true;
        h.returnToList();
        assertEquals(3, h.page);
        assertEquals("mod", h.search);
        assertFalse(h.sensitiveOnly);
        assertNull(h.rankName);
    }

    @Test public void sensitiveFilterCombinesCategorySearchAndCustomNodes() {
        var known = List.of("fstaffmode.ban", "fstaffmode.ranks", "fstaffmode.config");
        var active = List.of("other.*", "fstaffmode.ranks", "fstaffmode.ban");
        assertEquals(List.of("fstaffmode.ranks", "other.*"),
                AdminMenu.permissions(known, active, RankEditPolicy.Category.ASSIGNED, "", true));
        assertEquals(List.of("fstaffmode.config"),
                AdminMenu.permissions(known, active, RankEditPolicy.Category.MANAGEMENT, "CONFIG", true));
        assertTrue(AdminMenu.permissions(known, active, RankEditPolicy.Category.SANCTIONS, "", true).isEmpty());
    }

    @Test public void onlyPlainMouseClicksTriggerEditorActions() {
        for (var click : ClickType.values()) {
            assertEquals(click == ClickType.LEFT || click == ClickType.RIGHT, AdminMenu.accepts(click));
        }
    }

    @Test public void durationKeepsMinutesWhenNotAWholeHour() {
        assertEquals("7 d", AdminMenu.duration(7L * 86_400_000));
        assertEquals("2 h", AdminMenu.duration(7_200_000L));
        assertEquals("75 min", AdminMenu.duration(4_500_000L));
    }
}
