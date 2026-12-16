package com.freddyold.fstaffcore.lang;

import com.freddyold.fstaffcore.FStaffCore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import com.freddyold.fstaffcore.util.SafeMessage;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Loads lang/*.yml files, tracks each player's chosen language, and renders
 * messages through MiniMessage. Falls back to the server default language
 * whenever a key is missing for a player's chosen language.
 */
public class LangManager {

    private final FStaffCore plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final Map<String, YamlConfiguration> languages = new ConcurrentHashMap<>();
    private final Map<UUID, String> playerLanguage = new ConcurrentHashMap<>();
    private String defaultLanguage;

    public LangManager(FStaffCore plugin) {
        this.plugin = plugin;
        this.defaultLanguage = plugin.getConfig().getString("general.default-language", "es");
        loadLanguages();
    }

    private void loadLanguages() {
        File langFolder = new File(plugin.getDataFolder(), "lang");
        File[] files = langFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            String code = file.getName().replace(".yml", "");
            YamlConfiguration config = new YamlConfiguration();
            boolean validFile = true;
            try {
                config.load(file);
            } catch (java.io.IOException | org.bukkit.configuration.InvalidConfigurationException error) {
                validFile = false;
                plugin.getLogger().warning("No se pudo leer " + file.getName() + "; se conserva el archivo y se usan textos de respaldo.");
            }
            var bundled = plugin.getResource("lang/" + code + ".yml");
            if (bundled != null) {
                try (var reader = new InputStreamReader(bundled, StandardCharsets.UTF_8)) {
                    YamlConfiguration defaults = YamlConfiguration.loadConfiguration(reader);
                    boolean migrated = validFile && CosmeticTextMigration.migrate(code, config, defaults);
                    boolean missing = installDefaults(config, defaults) || migrated;
                    if (validFile && missing) config.save(file);
                } catch (java.io.IOException error) {
                    plugin.getLogger().warning("No se pudieron cargar los textos de respaldo: " + code);
                }
            }
            languages.put(code, config);
        }
        if (!languages.containsKey(defaultLanguage) && !languages.isEmpty()) {
            defaultLanguage = languages.keySet().iterator().next();
        }
    }

    static boolean installDefaults(YamlConfiguration config, YamlConfiguration defaults) {
        // YAML 1.1 interpreta on/off sin comillas como claves booleanas.
        boolean migrated = false;
        for (String key : List.of("on", "off")) {
            String path = "rank-editor." + key;
            String previous = "rank-editor." + key.equals("on");
            if (!config.contains(path, true) && config.isString(previous)) {
                config.set(path, config.getString(previous));
                migrated = true;
            }
        }
        boolean missing = migrated || defaults.getKeys(true).stream().anyMatch(key -> !config.contains(key, true));
        config.setDefaults(defaults);
        config.options().copyDefaults(true);
        return missing;
    }

    static boolean isCustomized(YamlConfiguration config, String key) {
        return config.contains(key) && (config.getDefaults() == null
                || !java.util.Objects.equals(config.get(key), config.getDefaults().get(key)));
    }

    public boolean hasCustomText(Player player, String key) {
        YamlConfiguration config = languages.get(getPlayerLanguage(player));
        return config != null && isCustomized(config, key);
    }

    public void reload() {
        languages.clear();
        defaultLanguage = plugin.getConfig().getString("general.default-language", "es");
        loadLanguages();
    }

    public List<String> availableLanguages() {
        return List.copyOf(languages.keySet());
    }

    public void setPlayerLanguage(Player player, String code) {
        if (languages.containsKey(code)) {
            playerLanguage.put(player.getUniqueId(), code);
        }
    }

    public void clearPlayerLanguage(UUID playerId) {
        playerLanguage.remove(playerId);
    }

    public String getPlayerLanguage(Player player) {
        return playerLanguage.getOrDefault(player.getUniqueId(), defaultLanguage);
    }

    /**
     * Resolves a raw string for a key, honoring the player's language and
     * falling back to the default language, then to the key itself if truly
     * missing from every file (so a typo never crashes a listener).
     */
    private String raw(Player player, String key) {
        String lang = player != null ? getPlayerLanguage(player) : defaultLanguage;
        String value = resolve(lang, key);
        if (value == null && !lang.equals(defaultLanguage)) {
            value = resolve(defaultLanguage, key);
        }
        return value != null ? value : key;
    }

    private String resolve(String lang, String key) {
        YamlConfiguration config = languages.get(lang);
        if (config == null) {
            return null;
        }
        if (config.isList(key)) {
            List<String> options = config.getStringList(key);
            if (options.isEmpty()) {
                return null;
            }
            return options.get(ThreadLocalRandom.current().nextInt(options.size()));
        }
        return config.getString(key);
    }

    public Component component(Player player, String key, String... placeholders) {
        return miniMessage.deserialize(text(player, key, placeholders));
    }

    /** Un lore es una lista completa, no una frase elegida al azar. */
    public List<String> lines(Player player, String key) {
        String code = player == null ? defaultLanguage : getPlayerLanguage(player);
        YamlConfiguration config = languages.get(code);
        if (config == null || !config.contains(key)) config = languages.get(defaultLanguage);
        if (config == null) return List.of();
        return config.isList(key) ? config.getStringList(key) : List.of(config.getString(key, key));
    }

    public String text(Player player, String key, String... placeholders) {
        return SafeMessage.format(raw(player, key), placeholders);
    }

    /** Use this for chat; component() remains the unchanged rendering path for menus and screens. */
    public Component chatComponent(Player player, String key, String... placeholders) {
        Component body = component(player, key, placeholders);
        if (player != null && hasCustomText(player, key)) return body;
        String lang = player != null ? getPlayerLanguage(player) : defaultLanguage;
        return ChatTheme.render(key, "es".equalsIgnoreCase(lang), body);
    }

    public void send(Player player, String key, String... placeholders) {
        player.sendMessage(chatComponent(player, key, placeholders));
    }

}
