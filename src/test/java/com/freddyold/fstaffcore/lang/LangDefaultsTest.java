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
    @Test public void bundledLanguagesAndConfigurationParseWithRequiredKeys() throws Exception {
        for (String code : new String[]{"es", "en"}) {
            try (var stream = getClass().getResourceAsStream("/lang/" + code + ".yml")) {
                assertNotNull(stream);
                var cfg = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
                for (String key : new String[]{"history.title", "history.filter", "history.confirm", "history.saved",
                        "history.state-yes", "history.state-no", "sanctions.staff-applied", "sanctions.public-tempban", "vanish.silent-container-peek"}) assertNotNull(key, cfg.getString(key));
            }
        }
        try (var stream = getClass().getResourceAsStream("/plugin.yml")) {
            var cfg = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
            assertEquals("1.1.0", cfg.getString("version")); assertTrue(cfg.contains("permissions.fstaffmode.history.manage"));
        }
    }
}
