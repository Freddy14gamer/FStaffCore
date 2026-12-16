package com.freddyold.fstaffcore.lang;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import java.util.List;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

public class CosmeticTextMigrationTest {
    @Test public void onlyExactStockTextChangesAndMigrationIsIdempotent() {
        var saved = new YamlConfiguration();
        var bundled = new YamlConfiguration();
        String title = "easteregg.cosmetics.mention.title";
        String custom = "easteregg.cosmetics.join.message";
        saved.set(title, "<gradient:gold:white><bold>GRACIAS</bold></gradient>");
        saved.set(custom, "Mi bienvenida");
        bundled.set(title, "Ey, soy yo.");
        bundled.set(custom, "Buenas");
        assertTrue(CosmeticTextMigration.migrate("es", saved, bundled));
        assertEquals("Ey, soy yo.", saved.getString(title));
        assertEquals("Mi bienvenida", saved.getString(custom));
        assertFalse(CosmeticTextMigration.migrate("es", saved, bundled));
    }

    @Test public void unsupportedLanguageAndMissingDefaultsAreUntouched() {
        var saved = new YamlConfiguration();
        saved.set("easteregg.cosmetics.mention.title", "<gradient:gold:white><bold>THANK YOU</bold></gradient>");
        assertFalse(CosmeticTextMigration.migrate("en", saved, new YamlConfiguration()));
        assertFalse(CosmeticTextMigration.migrate("fr", saved, new YamlConfiguration()));
    }
    @Test public void migratesPreviousTemporaryBanInBothLanguagesWithoutReplacingCustomText() {
        String key = "sanction-screen.ban-temporary";
        for (String code : List.of("es", "en")) {
            var input = getClass().getResourceAsStream("/lang/" + code + ".yml");
            assertNotNull(input);
            var defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(input, StandardCharsets.UTF_8));
            var saved = new YamlConfiguration();
            String updated = defaults.getString(key);
            assertNotNull(updated);
            String old = updated.replace(code.equals("es") ?
                    "<gold>Tiempo restante:</gold> <white>{remaining}</white>\n" :
                    "<gold>Time remaining:</gold> <white>{remaining}</white>\n", "");
            assertNotEquals(updated, old);
            saved.set(key, old);
            assertTrue(CosmeticTextMigration.migrate(code, saved, defaults));
            assertEquals(updated, saved.getString(key));
            assertFalse(CosmeticTextMigration.migrate(code, saved, defaults));
            saved.set(key, old + "\nCustom");
            assertFalse(CosmeticTextMigration.migrate(code, saved, defaults));
            assertEquals(old + "\nCustom", saved.getString(key));
        }
    }

}
