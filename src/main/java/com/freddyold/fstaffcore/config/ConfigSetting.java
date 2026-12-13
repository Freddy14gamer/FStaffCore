package com.freddyold.fstaffcore.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.util.List;

/** Cada opcion conserva su tipo y explica como se aplica. */
public record ConfigSetting(String path, Kind kind, Object defaultValue) {
    public enum Kind { BOOLEAN, INTEGER, DECIMAL, TEXT, LIST, RECORDS }

    public boolean editable() { return !path.equals("config-version") && !path.equals("integrations.storage-type"); }

    public String applyMode() {
        if (path.startsWith("kit.items.") || path.startsWith("vanish.dye-")) return "kit";
        if (path.startsWith("console.") || path.startsWith("metrics.")) return "restart";
        return "live";
    }

    public Object parse(String input) {
        String text = input.trim();
        if (text.length() > 4096) throw new IllegalArgumentException("input-long");
        try {
            return switch (kind) {
                case BOOLEAN -> {
                    if (!text.equalsIgnoreCase("true") && !text.equalsIgnoreCase("false"))
                        throw new IllegalArgumentException("boolean");
                    yield Boolean.parseBoolean(text);
                }
                case INTEGER -> Long.parseLong(text);
                case DECIMAL -> Double.parseDouble(text);
                case TEXT -> text.equals("\"\"") ? "" : text;
                case LIST, RECORDS -> {
                    var yaml = new YamlConfiguration();
                    yaml.loadFromString("value: " + text);
                    Object value = yaml.get("value");
                    if (!(value instanceof List<?>)) throw new IllegalArgumentException("list");
                    yield value;
                }
            };
        } catch (org.bukkit.configuration.InvalidConfigurationException | NumberFormatException error) {
            throw new IllegalArgumentException("format");
        }
    }
}
