package com.freddyold.fstaffcore.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.*;

/** Las opciones editables y el yml comparten las mismas reglas. */
public class ConfigurationSchemaTest {
    private YamlConfiguration defaults() throws Exception {
        try (var input = getClass().getResourceAsStream("/config.yml")) {
            var value = new YamlConfiguration();
            value.load(new InputStreamReader(input, StandardCharsets.UTF_8)); return value;
        }
    }
    private void rejects(String path, Object value, String rule) throws Exception {
        var cfg = defaults(); var schema = new ConfigurationSchema(cfg); cfg.set(path, value);
        assertTrue(path, schema.validate(cfg).stream().anyMatch(i -> i.path().equals(path) && i.rule().startsWith(rule)));
    }
    @Test public void allBundledDefaultsPassAndEveryLeafHasAMatchingSetting() throws Exception {
        var cfg = defaults(); var schema = new ConfigurationSchema(cfg);
        assertEquals(List.of(), schema.validate(cfg));
        long leaves = cfg.getKeys(true).stream().filter(k -> !cfg.isConfigurationSection(k)).count();
        assertEquals(leaves, schema.settings().size()); assertTrue(leaves > 150);
        assertNotNull(schema.setting("kit.items.build-axe.enabled"));
        assertNotNull(schema.setting("sanctions.predefined-reasons"));
        assertFalse(schema.setting("integrations.storage-type").editable());
        assertFalse(schema.setting("config-version").editable());
    }
    @Test public void incorrectTypesAndUnsafeIntervalsAreRejected() throws Exception {
        rejects("gui.auto-refresh.enabled", "yes", "type-boolean");
        rejects("gui.auto-refresh.interval-ticks", 0, "range:");
        rejects("analyzer.buffer-seconds", 61, "range:");
        rejects("reports.cooldown-seconds", Double.NaN, "type-integer");
        rejects("gui.click-cooldown-ms", 20, "range:");
        rejects("freeze-scoreboard.lines", java.util.Collections.nCopies(16, "line"), "list-size");
    }
    @Test public void kitCannotOverwriteAnotherEnabledTool() throws Exception {
        rejects("kit.items.freeze.slot", 0, "slot-duplicate");
        rejects("kit.items.freeze.slot", 9, "slot-range");
        var cfg = defaults(); var schema = new ConfigurationSchema(cfg);
        cfg.set("kit.items.teleport-compass.enabled", false); cfg.set("kit.items.freeze.slot", 0);
        assertTrue(schema.validate(cfg).isEmpty());
    }
    @Test public void dashboardButtonsCannotCollideOrReplaceNavigation() throws Exception {
        rejects("gui.panel.buttons.freeze.slot", 11, "slot-duplicate");
        rejects("gui.panel.buttons.freeze.slot", 4, "slot-range");
        rejects("gui.panel.buttons.freeze.slot", 18, "slot-range");
        rejects("gui.panel.buttons.freeze.slot", 53, "slot-range");
    }
    @Test public void choicesAndEffectMaterialsAreChecked() throws Exception {
        rejects("gui.theme.frame-material", "AIR", "material");
        rejects("gui.theme.frame-material", "NONEXISTENT", "material");
        rejects("esp.marker-particle", "REDSTONE", "particle-data");
        rejects("reports.notify-sound", "BAD_SOUND", "sound");
        rejects("freeze-chat.mode", "all-players", "mode");
        rejects("supervision.daily-summary-channel", "discord", "channel");
        rejects("integrations.storage-type", "mysql", "storage-sqlite");
    }
    @Test public void overlongLegacyFieldsAreRejected() throws Exception {
        rejects("freeze-scoreboard.title", "x".repeat(129), "text-length");
        rejects("general.staff-indicator-prefix", "x".repeat(65), "text-length");
    }
    @Test public void reasonsAndDurationsMatchTheActualSanctionLimits() throws Exception {
        rejects("sanctions.predefined-reasons", List.of(Map.of("internal", "", "public", "x")), "reasons");
        rejects("sanctions.predefined-reasons", List.of(Map.of("internal", "x".repeat(257), "public", "x")), "reasons");
        rejects("sanctions.predefined-durations", List.of("0h"), "duration");
        rejects("sanctions.predefined-durations", List.of("1w"), "duration");
        rejects("sanctions.predefined-durations", List.of("1s"), "duration");
        rejects("freeze.allowed-commands", List.of("/op"), "command");
    }
    @Test public void inputParserPreservesTypesAndRejectsMalformedValues() throws Exception {
        var schema = new ConfigurationSchema(defaults());
        assertEquals(40L, schema.setting("gui.auto-refresh.interval-ticks").parse("40"));
        assertEquals(32.5, schema.setting("esp.max-distance-blocks").parse("32.5"));
        assertEquals(false, schema.setting("gui.auto-refresh.enabled").parse("false"));
        assertEquals("", schema.setting("gui.panel.title").parse("\"\""));
        assertEquals(List.of("1h", "permanent"), schema.setting("sanctions.predefined-durations").parse("[1h, permanent]"));
        assertEquals(List.of(Map.of("internal", "Private", "public", "Public")),
                schema.setting("sanctions.predefined-reasons").parse("[{internal: Private, public: Public}]"));
        try { schema.setting("gui.auto-refresh.interval-ticks").parse("1.5"); fail(); } catch (IllegalArgumentException expected) { }
        try { schema.setting("sanctions.predefined-durations").parse("not-a-list"); fail(); } catch (IllegalArgumentException expected) { }
    }
    @Test public void unsafeActionsAndLegacySettingsAreReportedWithoutSecretValues() throws Exception {
        var cfg = defaults(); var schema = new ConfigurationSchema(cfg);
        cfg.set("integrations.mysql.password", "secret-value"); cfg.set("supervision.discord-webhook-url", "secret-webhook");
        cfg.set("freeze.disconnect-ban.enabled", true); cfg.set("freeze.disconnect-ban.auto", true);
        cfg.set("general.staff-indicator-public", true);
        var warnings = schema.warnings(cfg); assertEquals(4, warnings.size());
        assertFalse(warnings.toString().contains("secret-value")); assertFalse(warnings.toString().contains("secret-webhook"));
        assertNull(schema.setting("integrations.mysql.password"));
    }
    @Test public void applyModesDoNotPretendKitChangesReplaceTheCurrentInventory() throws Exception {
        var schema = new ConfigurationSchema(defaults());
        assertEquals("kit", schema.setting("kit.items.freeze.slot").applyMode());
        assertEquals("live", schema.setting("kit.lock-inventory").applyMode());
        assertEquals("restart", schema.setting("metrics.enabled").applyMode());
        assertEquals("live", schema.setting("integrations.placeholderapi").applyMode());
    }
    @Test public void theActualPreviousReleaseMigratesWithoutLosingAnyExistingOption() throws Exception {
        var old = new YamlConfiguration();
        try (var input = getClass().getResourceAsStream("/config-before-redesign.yml")) {
            assertNotNull(input); old.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        var before = new YamlConfiguration(); before.loadFromString(old.saveToString());
        var defaults = defaults(); assertTrue(ConfigurationFiles.mergeMissing(old, defaults));
        assertTrue(ConfigurationFiles.migrateLegacy(old));
        assertEquals(List.of(), new ConfigurationSchema(defaults).validate(old));
        for (String path : before.getKeys(true)) {
            if (before.isConfigurationSection(path) || path.equals("easter-egg.freddyold-sound")) continue;
            assertEquals(path, before.get(path), old.get(path));
        }
        assertEquals("GRAY_STAINED_GLASS_PANE", old.getString("gui.history.frame-material"));
        assertFalse(old.getBoolean("general.staff-indicator-public"));
    }
}
