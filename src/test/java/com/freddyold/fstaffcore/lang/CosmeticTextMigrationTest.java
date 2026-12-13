package com.freddyold.fstaffcore.lang;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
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
}
