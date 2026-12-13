package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.config.ConfigSetting;
import com.freddyold.fstaffcore.config.ConfigurationSchema;
import java.util.List;
import java.util.Locale;

/** El editor usa el mismo catalogo que valida el yml. */
public final class ConfigSchema {
    private ConfigSchema() { }
    public static List<ConfigSetting> entries(ConfigurationSchema schema, ConfigCategory category, String search) {
        String query = search.toLowerCase(Locale.ROOT);
        return schema.settings().stream()
                .filter(s -> category == null || ConfigCategory.forPath(s.path()) == category)
                .filter(s -> query.isEmpty() || s.path().toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }
}
