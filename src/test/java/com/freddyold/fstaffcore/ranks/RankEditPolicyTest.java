package com.freddyold.fstaffcore.ranks;

import com.freddyold.fstaffcore.gui.GuiPage;
import org.junit.Test;
import java.util.List;
import java.util.ArrayList;
import static org.junit.Assert.*;

/** Listas grandes y entradas del chat mantienen identidad y formato valido. */
public class RankEditPolicyTest {
    private void rejects(Runnable operation) { try { operation.run(); fail(); } catch (IllegalArgumentException expected) { } }
    @Test public void rankNamesArePortableAndCannotCreateYamlPaths() {
        assertEquals("moderador_sr", RankEditPolicy.name(" Moderador_Sr "));
        for (String name : List.of("", "a.b", "a/b", "a b", "a".repeat(33))) rejects(() -> RankEditPolicy.name(name));
    }
    @Test public void permissionNodesAllowWildcardsButRejectMalformedSegments() {
        assertEquals("fstaffmode.freeze", RankEditPolicy.permission(" FStaffMode.Freeze "));
        assertEquals("*", RankEditPolicy.permission("*")); assertEquals("plugin.*", RankEditPolicy.permission("plugin.*"));
        for (String node : List.of("", "a..b", "a b", "/op", "a.*.b", "a".repeat(129))) rejects(() -> RankEditPolicy.permission(node));
    }
    @Test public void hierarchyAndPrefixInputsAreBounded() {
        assertEquals(0, RankEditPolicy.weight("0")); assertEquals(1000000, RankEditPolicy.weight("1000000"));
        for (String weight : List.of("-1", "1000001", "2.5", "2147483648")) rejects(() -> RankEditPolicy.weight(weight));
        assertEquals("", RankEditPolicy.prefix("\"\"")); assertEquals("<aqua>Mod</aqua>", RankEditPolicy.prefix("<aqua>Mod</aqua>"));
        rejects(() -> RankEditPolicy.prefix("x".repeat(129))); rejects(() -> RankEditPolicy.prefix("a\nb"));
    }
    @Test public void catalogIncludesEveryKnownAndCustomAssignedNodeOnAllPages() {
        var known = java.util.stream.IntStream.range(0, 90).mapToObj(i -> "fstaffmode.custom" + i).toList();
        var assigned = List.of("other.node", known.get(0));
        var all = RankEditPolicy.entries(known, assigned, RankEditPolicy.Category.ALL, "");
        assertEquals(91, all.size()); var visible = new ArrayList<String>();
        for (int page = 0; page < GuiPage.of(all.size(), 0).pages(); page++) {
            GuiPage window = GuiPage.of(all.size(), page);
            for (int i = window.start(); i < window.end(); i++) { assertTrue(GuiPage.slot(i - window.start()) < 45); visible.add(all.get(i)); }
        }
        assertEquals(all, visible);
        assertEquals(List.of(known.get(0), "other.node"), RankEditPolicy.entries(known, assigned, RankEditPolicy.Category.ASSIGNED, ""));
        assertEquals(List.of("other.node"), RankEditPolicy.entries(known, assigned, RankEditPolicy.Category.OTHER, "OTHER"));
    }
    @Test public void sensitivePermissionsAndLocalizedNodesUseCorrectCategories() {
        for (String node : List.of("*", "plugin.*", "fstaffmode.ranks", "fstaffmode.admin", "fstaffmode.config", "fstaffmode.trainee", "fstaffmode.sanciones.bypass-approval")) assertTrue(node, RankEditPolicy.sensitive(node));
        assertFalse(RankEditPolicy.sensitive("fstaffmode.freeze"));
        assertEquals(RankEditPolicy.Category.SANCTIONS, RankEditPolicy.category("fstaffmode.sanciones"));
        assertEquals(RankEditPolicy.Category.SANCTIONS, RankEditPolicy.category("fstaffmode.notas"));
        assertEquals(RankEditPolicy.Category.MANAGEMENT, RankEditPolicy.category("fstaffmode.admin"));
    }
}
