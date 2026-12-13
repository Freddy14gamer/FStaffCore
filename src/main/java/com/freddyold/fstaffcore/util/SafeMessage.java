package com.freddyold.fstaffcore.util;

import java.util.HashMap;
import java.util.regex.Pattern;

/** El formato viene del yml; los valores de jugadores se muestran como texto. */
public final class SafeMessage {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-zA-Z0-9_-]+)}");
    private SafeMessage() { }

    public static String format(String template, String... values) {
        var replacements = new HashMap<String, String>();
        for (int i = 0; i + 1 < values.length; i += 2) replacements.put(values[i], ItemBuilder.escape(values[i + 1]));
        var matcher = PLACEHOLDER.matcher(template);
        return matcher.replaceAll(match -> java.util.regex.Matcher.quoteReplacement(
                replacements.getOrDefault(match.group(1), match.group())));
    }
}
