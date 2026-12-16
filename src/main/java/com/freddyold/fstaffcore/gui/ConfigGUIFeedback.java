package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.config.ConfigSetting;
import com.freddyold.fstaffcore.config.ConfigurationManager;
import com.freddyold.fstaffcore.config.ConfigurationSchema;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Only category names and rule identifiers reach the UI, never edited values. */
record ConfigGUIFeedback(String message, Map<ConfigCategory, List<String>> ruleGroups, ConfigCategory affectedCategory) {
    static ConfigGUIFeedback forResult(ConfigurationManager.Result result, ConfigSetting setting) {
        if (result.success() && "saved".equals(result.message())) {
            if (setting == null || !"restart".equals(setting.applyMode())) return null;
            return new ConfigGUIFeedback("ux-result-next-restart", Map.of(), ConfigCategory.forPath(setting.path()));
        }
        if (!List.of("invalid", "restart-required", "conflict", "file", "permission").contains(result.message())) return null;
        var rules = new EnumMap<ConfigCategory, List<String>>(ConfigCategory.class);
        for (ConfigurationSchema.Issue issue : result.issues()) {
            rules.computeIfAbsent(ConfigCategory.forPath(issue.path()), unused -> new ArrayList<>()).add(issue.rule());
        }
        rules.replaceAll((category, categoryRules) -> List.copyOf(categoryRules));
        var related = setting == null ? null : ConfigCategory.forPath(setting.path());
        return new ConfigGUIFeedback("result-" + result.message(), Collections.unmodifiableMap(rules), related);
    }
}
