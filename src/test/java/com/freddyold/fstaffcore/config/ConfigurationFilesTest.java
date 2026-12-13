package com.freddyold.fstaffcore.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

/** Migrar y guardar no borra opciones antiguas ni reemplaza un yml roto. */
public class ConfigurationFilesTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    @Test public void missingDefaultsPreserveFalseCustomTextAndUnknownSecrets() {
        var old = new YamlConfiguration(); old.set("gui.auto-refresh.enabled", false);
        old.set("gui.panel.title", "My custom title"); old.set("integrations.mysql.password", "private");
        var defaults = new YamlConfiguration(); defaults.set("gui.auto-refresh.enabled", true);
        defaults.set("gui.panel.title", "New default"); defaults.set("gui.theme.glow-active", true);
        assertTrue(ConfigurationFiles.mergeMissing(old, defaults)); assertFalse(old.getBoolean("gui.auto-refresh.enabled"));
        assertEquals("My custom title", old.getString("gui.panel.title"));
        assertEquals("private", old.getString("integrations.mysql.password"));
        assertTrue(old.getBoolean("gui.theme.glow-active")); assertFalse(ConfigurationFiles.mergeMissing(old, defaults));
    }
    @Test public void savePreservesPreviousFileAndKeepsOnlyTenOwnBackups() throws Exception {
        var path = folder.getRoot().toPath().resolve("config.yml"); var cfg = new YamlConfiguration();
        cfg.set("value", 0); ConfigurationFiles.save(path, cfg);
        var backupFolder = path.getParent().resolve("config-backups"); Files.createDirectories(backupFolder);
        Files.writeString(backupFolder.resolve("manual-backup.yml"), "keep this");
        for (int i = 1; i <= 14; i++) { cfg.set("value", i); ConfigurationFiles.save(path, cfg); }
        assertEquals(14, ConfigurationFiles.read(path).getInt("value"));
        try (var files = Files.list(backupFolder)) { assertEquals(11, files.count()); }
        assertEquals("keep this", Files.readString(backupFolder.resolve("manual-backup.yml")));
        try (var files = Files.list(path.getParent())) { assertFalse(files.anyMatch(p -> p.toString().endsWith(".tmp"))); }
    }
    @Test public void strictReadRejectsMalformedYamlWithoutChangingItsBytes() throws Exception {
        var path = folder.getRoot().toPath().resolve("config.yml"); String text = "broken: [unclosed";
        Files.writeString(path, text, StandardCharsets.UTF_8);
        try { ConfigurationFiles.read(path); fail(); } catch (org.bukkit.configuration.InvalidConfigurationException expected) { }
        assertEquals(text, Files.readString(path));
    }
    @Test public void comparisonIgnoresSectionObjectsButDetectsChangedValues() throws Exception {
        var a = new YamlConfiguration(); a.loadFromString("gui:\n  enabled: true\n");
        var b = new YamlConfiguration(); b.loadFromString(a.saveToString());
        assertTrue(ConfigurationManager.sameValues(a, b));
        b.set("gui.enabled", false); assertFalse(ConfigurationManager.sameValues(a, b));
        b.set("gui.enabled", true); b.set("custom.unknown", "preserve-me"); assertFalse(ConfigurationManager.sameValues(a, b));
    }
    @Test public void existingYamlCommentsSurviveMissingKeyMigrationAndSaving() throws Exception {
        var cfg = new YamlConfiguration(); cfg.loadFromString("# My comment\nexisting: false\n");
        var defaults = new YamlConfiguration(); defaults.loadFromString("# New comment\nnew-value: 3\n");
        assertTrue(ConfigurationFiles.mergeMissing(cfg, defaults));
        var path = folder.getRoot().toPath().resolve("config.yml"); ConfigurationFiles.save(path, cfg);
        String saved = Files.readString(path); assertTrue(saved.contains("My comment")); assertTrue(saved.contains("New comment"));
    }
    @Test public void legacySoundIsMigratedButOtherCustomSoundsArePreserved() {
        var cfg = new YamlConfiguration(); cfg.set("easter-egg.freddyold-sound", "UI_TOTEM_USE");
        assertTrue(ConfigurationFiles.migrateLegacy(cfg)); assertEquals("ITEM_TOTEM_USE", cfg.getString("easter-egg.freddyold-sound"));
        cfg.set("easter-egg.freddyold-sound", "BLOCK_NOTE_BLOCK_BELL");
        assertFalse(ConfigurationFiles.migrateLegacy(cfg)); assertEquals("BLOCK_NOTE_BLOCK_BELL", cfg.getString("easter-egg.freddyold-sound"));
    }
    @Test public void invalidSectionIsNotSilentlyReplacedDuringMigration() {
        var cfg = new YamlConfiguration(); cfg.set("gui", "not-a-map");
        var defaults = new YamlConfiguration(); defaults.set("gui.theme.glow-active", true);
        try { ConfigurationFiles.mergeMissing(cfg, defaults); fail(); } catch (IllegalArgumentException expected) { }
        assertEquals("not-a-map", cfg.getString("gui"));
    }
    @Test public void oversizedConfigurationCannotOverwriteTheExistingFile() throws Exception {
        var path = folder.getRoot().toPath().resolve("config.yml"); var cfg = new YamlConfiguration();
        cfg.set("value", "original"); ConfigurationFiles.save(path, cfg);
        cfg.set("value", "x".repeat(1_048_576));
        try { ConfigurationFiles.save(path, cfg); fail(); } catch (java.io.IOException expected) { }
        assertEquals("original", ConfigurationFiles.read(path).getString("value"));
    }
}
