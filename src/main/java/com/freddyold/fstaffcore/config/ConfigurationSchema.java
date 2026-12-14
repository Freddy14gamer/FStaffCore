package com.freddyold.fstaffcore.config;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/** El archivo incluido define el catalogo; las reglas frenan valores que rompen el plugin. */
public final class ConfigurationSchema {
    public record Issue(String path, String rule) { }
    private final List<ConfigSetting> settings;

    public ConfigurationSchema(YamlConfiguration defaults) {
        var result = new ArrayList<ConfigSetting>();
        for (String path : defaults.getKeys(true)) {
            Object value = defaults.get(path);
            if (value instanceof ConfigurationSection) continue;
            ConfigSetting.Kind kind = value instanceof Boolean ? ConfigSetting.Kind.BOOLEAN
                    : value instanceof Float || value instanceof Double ? ConfigSetting.Kind.DECIMAL
                    : value instanceof Number ? ConfigSetting.Kind.INTEGER
                    : value instanceof List<?> list ? (!list.isEmpty() && list.get(0) instanceof Map<?, ?>
                        ? ConfigSetting.Kind.RECORDS : ConfigSetting.Kind.LIST) : ConfigSetting.Kind.TEXT;
            result.add(new ConfigSetting(path, kind, value));
        }
        settings = List.copyOf(result);
    }

    public List<ConfigSetting> settings() { return settings; }
    public ConfigSetting setting(String path) { return settings.stream().filter(s -> s.path().equals(path)).findFirst().orElse(null); }

    public List<Issue> validate(YamlConfiguration config) {
        var issues = new ArrayList<Issue>();
        for (ConfigSetting setting : settings) {
            String error = validateValue(setting, config.get(setting.path()));
            if (error != null) issues.add(new Issue(setting.path(), error));
        }
        checkSlots(config, "kit.items", 0, 8, issues);
        checkSlots(config, "gui.panel.buttons", 9, 44, issues);
        return List.copyOf(issues);
    }

    private String validateValue(ConfigSetting setting, Object value) {
        String path = setting.path();
        boolean typeMatches = switch (setting.kind()) {
            case BOOLEAN -> value instanceof Boolean;
            case INTEGER -> value instanceof Number n && Double.isFinite(n.doubleValue()) && n.doubleValue() == n.longValue();
            case DECIMAL -> value instanceof Number n && Double.isFinite(n.doubleValue());
            case TEXT -> value instanceof String;
            case LIST, RECORDS -> value instanceof List<?>;
        };
        if (!typeMatches) return "type-" + setting.kind().name().toLowerCase(Locale.ROOT);
        if (value instanceof Number n) {
            double[] range = range(path);
            if (n.doubleValue() < range[0] || n.doubleValue() > range[1]) return "range:" + range[0] + ":" + range[1];
        }
        if (value instanceof String text) {
            if (text.length() > 4096 || text.indexOf('\0') >= 0) return "text-length";
            if (path.equals("freeze-scoreboard.title") && text.length() > 128) return "text-length";
            if (path.equals("general.staff-indicator-prefix") && text.length() > 64) return "text-length";
            if (path.endsWith("material") || path.startsWith("vanish.dye-")) {
                try { Material m = Material.valueOf(text); if (m.isAir() || !m.isItem()) return "material"; }
                catch (IllegalArgumentException error) { return "material"; }
            }
            if (path.contains("sound") && !text.isEmpty()) {
                try { com.freddyold.fstaffcore.util.PaperEffects.sound(text); } catch (IllegalArgumentException error) { return "sound"; }
            }
            if (path.endsWith("particle")) {
                try { if (com.freddyold.fstaffcore.util.PaperEffects.particle(text).getDataType() != Void.class) return "particle-data"; }
                catch (IllegalArgumentException error) { return "particle"; }
            }
            if (path.equals("freeze-chat.mode") && !List.of("radius", "direct").contains(text)) return "mode";
            if (path.equals("supervision.daily-summary-channel") && !List.of("staffchat", "console").contains(text)) return "channel";
            if (path.equals("integrations.storage-type") && !text.equals("sqlite")) return "storage-sqlite";
            if (path.equals("general.default-language") && !text.matches("[a-zA-Z0-9_-]{2,16}")) return "language";
            if (path.equals("freeze.disconnect-ban.reason") && text.isBlank()) return "empty";
        }
        if (value instanceof List<?> list) {
            if (list.size() > 64 || (path.equals("freeze-scoreboard.lines") && list.size() > 15)) return "list-size";
            if (setting.kind() == ConfigSetting.Kind.LIST) {
                if (list.stream().anyMatch(v -> !(v instanceof String text) || text.length() > 4096)) return "list-text";
                if (path.equals("sanctions.predefined-durations") && (list.isEmpty() || list.stream()
                        .map(String.class::cast).anyMatch(v -> !validDuration(v)))) return "duration";
                if (path.equals("freeze.allowed-commands") && list.stream().map(String.class::cast)
                        .anyMatch(v -> !v.matches("[a-z0-9_:-]{1,64}"))) return "command";
            } else {
                if (list.isEmpty() || list.stream().anyMatch(v -> !(v instanceof Map<?, ?> row)
                        || !(row.get("internal") instanceof String internal) || internal.isBlank() || internal.length() > 256
                        || !(row.get("public") instanceof String pub) || pub.isBlank() || pub.length() > 256)) return "reasons";
            }
        }
        return null;
    }

    private static boolean validDuration(String text) {
        if (text.equalsIgnoreCase("permanent")) return true;
        if (!text.matches("[1-9][0-9]{0,8}[mhd]")) return false;
        return true;
    }

    public static double[] range(String path) {
        if (path.equals("config-version")) return new double[]{1, 1};
        if (path.endsWith(".slot")) return new double[]{0, 53};
        if (path.equals("gui.history.lore-line-width")) return new double[]{24, 96};
        if (path.equals("gui.click-cooldown-ms")) return new double[]{100, 2000};
        if (path.equals("analyzer.buffer-seconds")) return new double[]{1, 60};
        if (path.equals("analyzer.cooldown-seconds") || path.equals("reports.cooldown-seconds")) return new double[]{1, 3600};
        if (path.equals("gui.theme.motion-interval-ticks")) return new double[]{5, 40};
        if (path.equals("gui.auto-refresh.interval-ticks")) return new double[]{20, 1200};
        if (path.endsWith("interval-ticks")) return new double[]{5, 1200};
        if (path.endsWith("max-distance-blocks") || path.equals("freeze-chat.radius-blocks")) return new double[]{1, 1024};
        if (path.equals("easter-egg.freddyold-resistance-level")) return new double[]{0, 255};
        if (path.equals("easter-egg.freddyold-god-prefix-days")) return new double[]{1, 365};
        if (path.endsWith("seconds")) return new double[]{1, 600};
        return new double[]{0, 1000000};
    }

    private static void checkSlots(YamlConfiguration config, String path, int min, int max, List<Issue> issues) {
        ConfigurationSection section = config.getConfigurationSection(path);
        if (section == null) return;
        var occupied = new HashMap<Integer, String>();
        for (String key : section.getKeys(false)) {
            if (!section.getBoolean(key + ".enabled", true)) continue;
            String field = path + "." + key + ".slot";
            int slot = section.getInt(key + ".slot", -1);
            if (slot < min || slot > max || (path.startsWith("gui.") && slot % 9 == 0 || path.startsWith("gui.") && slot % 9 == 8))
                issues.add(new Issue(field, "slot-range"));
            else {
                String previous = occupied.putIfAbsent(slot, field);
                if (previous != null) {
                    Issue first = new Issue(previous, "slot-duplicate");
                    if (!issues.contains(first)) issues.add(first);
                    issues.add(new Issue(field, "slot-duplicate"));
                }
            }
        }
    }

    public List<String> warnings(YamlConfiguration config) {
        var warnings = new ArrayList<String>();
        for (String path : List.of("general.tablist-format", "general.name-prefix", "vanish.supervanish-afk-alert-minutes",
                "freeze.message-to-frozen", "performance", "languages", "analyzer.alert-thresholds", "integrations.mysql", "supervision.discord-webhook-url")) {
            if (config.contains(path, true)) warnings.add(path + " (legacy)");
        }
        if (config.getBoolean("freeze.disconnect-ban.enabled") && config.getBoolean("freeze.disconnect-ban.auto"))
            warnings.add("freeze.disconnect-ban.auto (permanent)");
        if (config.getBoolean("general.staff-indicator-public")) warnings.add("general.staff-indicator-public (privacy)");
        return List.copyOf(warnings);
    }
}
