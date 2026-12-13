package com.freddyold.fstaffcore.ranks;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import java.nio.file.Files;
import java.util.Map;
import static org.junit.Assert.*;

/** Reiniciar no pierde nodos con puntos y el archivo anterior sigue siendo recuperable. */
public class RankFilesTest {
    @Test public void dottedAndWildcardNodesSurviveARealYamlRoundTrip() throws Exception {
        var expected = Map.of("fstaffmode.freeze", -1L, "other.plugin.*", 1800000000000L, "*", -1L);
        var yaml = new YamlConfiguration(); RankFiles.writePermissions(yaml, "player-permissions.player", expected);
        var restored = new YamlConfiguration(); restored.loadFromString(yaml.saveToString());
        assertEquals(expected, RankFiles.readPermissions(restored, "player-permissions.player"));
    }
    @Test public void legacyNestedNodesAreReconstructedWithoutLosingTheirDurations() throws Exception {
        var old = new YamlConfiguration(); old.set("player-permissions.player.fstaffmode.freeze", -1L);
        old.set("player-permissions.player.plugin.deep.node", 1800000000000L);
        var loaded = new YamlConfiguration(); loaded.loadFromString(old.saveToString());
        var expected = Map.of("fstaffmode.freeze", -1L, "plugin.deep.node", 1800000000000L);
        assertEquals(expected, RankFiles.readPermissions(loaded, "player-permissions.player"));
        RankFiles.writePermissions(loaded, "player-permissions.player", expected);
        var modern = new YamlConfiguration(); modern.loadFromString(loaded.saveToString());
        assertEquals(expected, RankFiles.readPermissions(modern, "player-permissions.player"));
    }
    @Test public void emptyListsDoNotCreateBogusPermissionNodes() throws Exception {
        var yaml = new YamlConfiguration(); RankFiles.writePermissions(yaml, "player-permissions.player", Map.of());
        var restored = new YamlConfiguration(); restored.loadFromString(yaml.saveToString());
        assertTrue(RankFiles.readPermissions(restored, "player-permissions.player").isEmpty());
    }
    @Test public void atomicSaveKeepsThePreviousFileAndNoTemporaryFiles() throws Exception {
        var folder = Files.createTempDirectory("fstaff-ranks-test-"); var path = folder.resolve("ranks.yml");
        try {
            var yaml = new YamlConfiguration(); yaml.set("ranks.mod.weight", 10); RankFiles.save(path, yaml);
            String before = Files.readString(path); yaml.set("ranks.mod.weight", 20); RankFiles.save(path, yaml);
            assertEquals(before, Files.readString(folder.resolve("ranks.yml.bak")));
            assertEquals(20, YamlConfiguration.loadConfiguration(path.toFile()).getInt("ranks.mod.weight"));
            try (var files = Files.list(folder)) { assertEquals(2L, files.count()); }
        } finally { Files.deleteIfExists(path); Files.deleteIfExists(folder.resolve("ranks.yml.bak")); Files.delete(folder); }
    }
}
