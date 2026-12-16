package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.config.ConfigSetting;
import com.freddyold.fstaffcore.config.ConfigurationManager;
import com.freddyold.fstaffcore.config.ConfigurationSchema;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;

public class ConfigUXTest {
    @Test public void searchCombinesWordsAcrossNameKeyAndCategory() {
        String[] fields = {"gui.theme.click-sounds", "<yellow>Sonído al hacer clic</yellow>", "Menús"};
        assertTrue(ConfigGUI.matches("menus sonido click", fields));
        assertTrue(ConfigGUI.matches("click-sounds", fields));
        assertFalse(ConfigGUI.matches("click inventario", fields));
    }

    @Test public void globalAuditAndSearchAlwaysOpenDetailsFirst() {
        var holder = new ConfigGUIHolder(ConfigGUIHolder.Stage.CATEGORIES, null, null);
        assertFalse(holder.browseOnly());
        holder.globalSearch("", true);
        assertTrue(holder.browseOnly());
        holder.applyFilter = "restart";
        holder.globalSearch("consola", true);
        assertTrue(holder.browseOnly());
        assertEquals("restart", holder.applyFilter);
        assertTrue(holder.restoreSearchOrigin());
        assertFalse(holder.browseOnly());
        assertEquals("", holder.applyFilter);
    }

    @Test public void modifiedFilterCyclesBothDirections() {
        assertEquals("live", ConfigGUI.nextApplyFilter("", false));
        assertEquals("kit", ConfigGUI.nextApplyFilter("live", false));
        assertEquals("restart", ConfigGUI.nextApplyFilter("kit", false));
        assertEquals("", ConfigGUI.nextApplyFilter("restart", false));
        assertEquals("restart", ConfigGUI.nextApplyFilter("", true));
    }

    @Test public void feedbackGroupsErrorsWithoutKeepingConfigPaths() {
        var result = new ConfigurationManager.Result(false, "invalid", List.of(
                new ConfigurationSchema.Issue("gui.first", "slot-duplicate"),
                new ConfigurationSchema.Issue("reports.second", "range:1:60"),
                new ConfigurationSchema.Issue("gui.third", "slot-range")));
        var summary = ConfigGUIFeedback.forResult(result, null);
        assertEquals("result-invalid", summary.message());
        assertEquals(List.of("slot-duplicate", "slot-range"), summary.ruleGroups().get(ConfigCategory.MENUS));
        assertEquals(List.of("range:1:60"), summary.ruleGroups().get(ConfigCategory.REPORTS));
        assertFalse(summary.toString().contains("gui.first"));
    }

    @Test public void feedbackDistinguishesRestartModesAndUnchangedLiveSuccess() {
        var saved = new ConfigurationManager.Result(true, "saved", List.of());
        var restart = new ConfigSetting("metrics.enabled", ConfigSetting.Kind.BOOLEAN, true);
        var live = new ConfigSetting("reports.enabled", ConfigSetting.Kind.BOOLEAN, true);
        assertNull(ConfigGUIFeedback.forResult(saved, live));
        var declaredRestart = ConfigGUIFeedback.forResult(saved, restart);
        assertEquals("ux-result-next-restart", declaredRestart.message());
        assertEquals(ConfigCategory.INTEGRATIONS, declaredRestart.affectedCategory());
        assertEquals("result-restart-required", ConfigGUIFeedback.forResult(
                new ConfigurationManager.Result(true, "restart-required", List.of()), live).message());
    }

    @Test public void newConfigCopyComparisonAndFeedbackLabelsExistInBothLocales() {
        for (String lang : List.of("es", "en")) {
            var stream = getClass().getResourceAsStream("/lang/" + lang + ".yml");
            assertNotNull(stream);
            try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                var text = YamlConfiguration.loadConfiguration(reader);
                for (String key : List.of("ux-bundled-default", "ux-copy-path-message", "ux-apply-filter", "ux-result-title", "ux-rule-count"))
                    assertNotNull(lang + ": " + key, text.getString("config-editor." + key));
                assertTrue(text.getString("config-editor.ux-copy-path-message").contains("{path}"));
                assertTrue(text.getString("config-editor.ux-rule-count").contains("{count}"));
            } catch (java.io.IOException error) { throw new AssertionError(error); }
        }
    }
}
