package com.freddyold.fstaffcore.lang;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

/** Agrega claves nuevas sin sustituir las traducciones personalizadas. */
public class LangDefaultsTest {
    @Test public void languageDefaultsKeepOverridesAndExposeNewKeys() {
        var configured = new YamlConfiguration(); configured.set("sanctions.announce-kick", "Custom legacy text");
        var defaults = new YamlConfiguration(); defaults.set("sanctions.announce-kick", "Old default");
        defaults.set("sanctions.public-kick", "New default"); defaults.set("history.filter", "Filter");
        assertTrue(LangManager.installDefaults(configured, defaults));
        assertEquals("Custom legacy text", configured.getString("sanctions.announce-kick"));
        assertEquals("Filter", configured.getString("history.filter"));
        assertTrue(LangManager.isCustomized(configured, "sanctions.announce-kick"));
        assertFalse(LangManager.isCustomized(configured, "sanctions.public-kick"));
        var saved = YamlConfiguration.loadConfiguration(new java.io.StringReader(configured.saveToString()));
        assertEquals("New default", saved.getString("sanctions.public-kick"));
        assertFalse(LangManager.installDefaults(saved, defaults));
    }
    @Test public void migrateUnquotedPermissionLabelsWithoutOverwritingCustomText() throws Exception {
        var old = new YamlConfiguration();
        old.loadFromString("rank-editor:\n  on: custom-enabled\n  off: custom-disabled\n");
        var defaults = new YamlConfiguration();
        defaults.set("rank-editor.on","enabled");
        defaults.set("rank-editor.off","disabled");
        LangManager.installDefaults(old,defaults);
        assertEquals("custom-enabled",old.getString("rank-editor.on"));
        assertEquals("custom-disabled",old.getString("rank-editor.off"));
        var roundTrip = YamlConfiguration.loadConfiguration(new java.io.StringReader(old.saveToString()));
        assertEquals("custom-enabled",roundTrip.getString("rank-editor.on"));
        assertEquals("custom-disabled",roundTrip.getString("rank-editor.off"));
    }

    @Test public void reportRefreshAndSqliteProbeMessagesAreLocalized() throws Exception {
        for (String code : new String[]{"es", "en"}) {
            try (var stream = getClass().getResourceAsStream("/lang/" + code + ".yml")) {
                assertNotNull(stream);
                var cfg = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
                for (String key : new String[]{"suite.refresh", "fs-inbox-features.refresh-hint", "fs-inbox-features.refreshing",
                        "fs-inbox-features.refresh-stale",
                        "config-editor.diag-db-probe-error"}) {
                    String value = cfg.getString(key);
                    assertNotNull(code + ": " + key, value);
                    assertFalse(code + ": " + key, value.isBlank());
                }
                String probeOk = cfg.getString("config-editor.diag-db-probe-ok");
                assertNotNull(code + ": config-editor.diag-db-probe-ok", probeOk);
                assertTrue(code + ": elapsed-time placeholder", probeOk.contains("{ms}"));
            }
        }
    }

    @Test public void bundledLanguagesAndConfigurationParseWithRequiredKeys() throws Exception {
        for (String code : new String[]{"es", "en"}) {
            try (var stream = getClass().getResourceAsStream("/lang/" + code + ".yml")) {
                assertNotNull(stream);
                var cfg = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
                for (String key : new String[]{"rank-editor.on", "rank-editor.off", "history.title", "history.filter", "history.confirm", "history.saved",
                        "history.state-yes", "history.state-no", "sanctions.staff-applied", "sanctions.public-tempban", "vanish.silent-container-peek"}) assertNotNull(key, cfg.getString(key));
            }
        }
        try (var stream = getClass().getResourceAsStream("/plugin.yml")) {
            var cfg = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
            assertEquals("1.2.1", cfg.getString("version")); assertTrue(cfg.contains("permissions.fstaffmode.history.manage"));
        }
    }
}
