package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.config.ConfigSetting;
import com.freddyold.fstaffcore.config.ConfigurationSchema;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import static org.junit.Assert.*;

/** Los accesos simples no esconden ajustes ni mezclan grupos enormes. */
public class ConfigNavigationTest {
    private YamlConfiguration load(String name) throws Exception {
        try (var input = getClass().getResourceAsStream("/" + name)) {
            assertNotNull(input); var yaml = new YamlConfiguration();
            yaml.load(new InputStreamReader(input, StandardCharsets.UTF_8)); return yaml;
        }
    }
    @Test public void everyEditableSettingBelongsToASmallTaskOrDirectCategory() throws Exception {
        var schema = new ConfigurationSchema(load("config.yml"));
        for (var category : ConfigCategory.values()) {
            var topics = new ArrayList<ConfigTopic>();
            for (var topic : ConfigTopic.topics(category, "")) {
                if (topic.branch()) topics.addAll(ConfigTopic.topics(category, topic.key())); else topics.add(topic);
            }
            if (topics.isEmpty()) continue;
            for (var setting : ConfigSchema.entries(schema, category, "")) if (setting.editable())
                assertEquals(setting.path(), 1, topics.stream().filter(t -> t.accepts(setting)).count());
            for (var topic : topics) assertTrue(topic.key(), schema.settings().stream().filter(topic::accepts).count() <= 9);
        }
    }
    @Test public void taskLabelsExistInBothLanguages() throws Exception {
        for (String code : new String[]{"es", "en"}) {
            var lang = load("lang/" + code + ".yml");
            for (var category : ConfigCategory.values()) {
                assertNotNull(lang.getString("config-editor.category-help." + category.key()));
                for (var topic : ConfigTopic.topics(category, "")) assertNotNull(code + " " + topic.key(), lang.getString("config-editor.topics." + topic.key()));
            }
            assertNotNull(lang.getString("config-editor.seconds-input-prompt"));
        }
    }
    @Test public void simpleLayoutsDoNotOverlapNavigationOrFrames() {
        var slots = new HashSet<Integer>();
        for (int i = 0; i < 9; i++) {
            int slot = ConfigGUI.simpleSlot(i); assertTrue(slots.add(slot));
            assertTrue(slot >= 10 && slot <= 43 && slot % 9 != 0 && slot % 9 != 8);
        }
        slots.clear();
        for (int i = 0; i < ConfigCategory.values().length; i++) assertTrue(slots.add(ConfigGUI.categorySlot(i)));
    }
    @Test public void secondsConvertExactlyAndOrdinaryNumbersStayUnchanged() {
        var ticks = new ConfigSetting("gui.auto-refresh.interval-ticks", ConfigSetting.Kind.INTEGER, 40);
        assertEquals(40L, ConfigNumberInput.parse(ticks, "2"));
        assertEquals(10L, ConfigNumberInput.parse(ticks, "0.5"));
        assertEquals(1L, ConfigNumberInput.parse(ticks, "0.05"));
        var ms = new ConfigSetting("gui.click-cooldown-ms", ConfigSetting.Kind.INTEGER, 250);
        assertEquals(250L, ConfigNumberInput.parse(ms, "250"));
    }
    @Test public void fractionalTicksAndOverflowAreRejectedWithoutRounding() {
        var ticks = new ConfigSetting("esp.marker-interval-ticks", ConfigSetting.Kind.INTEGER, 10);
        for (String input : new String[]{"0.001", "NaN", "Infinity", "1e999", "oops"}) {
            try { ConfigNumberInput.parse(ticks, input); fail(input); } catch (IllegalArgumentException expected) { }
        }
    }
}
