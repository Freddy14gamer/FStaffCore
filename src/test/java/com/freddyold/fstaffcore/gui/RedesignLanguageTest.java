package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.config.ConfigurationSchema;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import net.kyori.adventure.text.minimessage.MiniMessage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

/** Los paneles nuevos no dependen de textos incrustados en un solo idioma. */
public class RedesignLanguageTest {
    private YamlConfiguration load(String name) throws Exception {
        try (var input = getClass().getResourceAsStream("/" + name)) {
            assertNotNull(name, input); var yaml = new YamlConfiguration();
            yaml.load(new InputStreamReader(input, StandardCharsets.UTF_8)); return yaml;
        }
    }
    @Test public void everySettingHasALabelAndEveryCategoryHasAnIconAndTitle() throws Exception {
        var schema = new ConfigurationSchema(load("config.yml"));
        for (String code : new String[]{"es", "en"}) {
            var lang = load("lang/" + code + ".yml");
            for (var setting : schema.settings()) {
                assertNotNull(code + " " + setting.path(), lang.getString("config-editor.settings." + setting.path()));
                assertNotNull(ConfigCategory.forPath(setting.path()));
            }
            for (var category : ConfigCategory.values()) {
                assertNotNull(category.icon); assertNotNull(lang.getString("config-editor.categories." + category.key()));
            }
        }
    }
    @Test public void everyDashboardButtonHasLocalizedNameAndLoreAndValidDefaultPosition() throws Exception {
        var cfg = load("config.yml");
        for (String code : new String[]{"es", "en"}) {
            var lang = load("lang/" + code + ".yml");
            for (var action : PanelAction.values()) {
                assertNotNull(lang.getString("dashboard.buttons." + action.key + ".name"));
                assertFalse(lang.getStringList("dashboard.buttons." + action.key + ".lore").isEmpty());
                assertEquals(action.slot, cfg.getInt("gui.panel.buttons." + action.key + ".slot"));
            }
        }
    }
    @Test public void newLanguageSectionsMatchAndMiniMessageTemplatesParse() throws Exception {
        var es = load("lang/es.yml"); var en = load("lang/en.yml");
        for (String section : new String[]{"config-editor", "dashboard", "sanction-wizard", "duration-menu", "review-chat", "rank-editor", "inventory-menu", "easteregg.cosmetics", "suite", "tracking", "admin-menu", "history-review", "sanction-review", "submit-report", "player-picker"}) {
            var spanish = es.getConfigurationSection(section); var english = en.getConfigurationSection(section);
            assertNotNull(spanish); assertNotNull(english); assertEquals(spanish.getKeys(true), english.getKeys(true));
            for (var language : new YamlConfiguration[]{es, en}) {
                for (String key : language.getConfigurationSection(section).getKeys(true)) {
                    String path = section + "." + key;
                    if (language.isString(path)) MiniMessage.miniMessage().deserialize(language.getString(path));
                    else if (language.isList(path)) for (String line : language.getStringList(path)) MiniMessage.miniMessage().deserialize(line);
                }
            }
        }
    }
    @Test public void searchesCanReachEveryCategoryAndEverySetting() throws Exception {
        var schema = new ConfigurationSchema(load("config.yml"));
        int count = 0;
        for (var category : ConfigCategory.values()) count += ConfigSchema.entries(schema, category, "").size();
        assertEquals(schema.settings().size(), count);
        assertEquals(2, ConfigSchema.entries(schema, null, "VANISH.DYE-").size());
        assertTrue(ConfigSchema.entries(schema, ConfigCategory.FREEZE, "vanish").isEmpty());
    }
}
