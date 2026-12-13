package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.ranks.RankEditPolicy;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Reglas compartidas por los dos editores administrativos. */
final class AdminMenu {
    private static final Pattern TAGS = Pattern.compile("<[^>]+>");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern BREAKS = Pattern.compile("[\\s._-]+");

    private AdminMenu() { }

    static String text(FStaffCore plugin, Player player, String key, String... args) {
        return plugin.lang().text(player, "admin-menu." + key, args);
    }

    static boolean accepts(ClickType click) {
        return click == ClickType.LEFT || click == ClickType.RIGHT;
    }

    static String normalized(String text) {
        String plain = TAGS.matcher(text).replaceAll("");
        String decomposed = Normalizer.normalize(plain.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return BREAKS.matcher(MARKS.matcher(decomposed).replaceAll("")).replaceAll(" ").strip();
    }

    static String compact(String text, int max) {
        return text.codePointCount(0, text.length()) > max
                ? text.substring(0, text.offsetByCodePoints(0, max - 1)) + "…" : text;
    }

    static List<String> permissions(List<String> known, List<String> assigned,
                                    RankEditPolicy.Category filter, String query, boolean sensitiveOnly) {
        List<String> result = RankEditPolicy.entries(known, assigned, filter, query);
        return sensitiveOnly ? result.stream().filter(RankEditPolicy::sensitive).toList() : result;
    }

    static String duration(long millis) {
        long minutes = millis / 60_000;
        if (minutes < 1) return millis / 1000 + " s";
        if (minutes % 1440 == 0) return minutes / 1440 + " d";
        if (minutes % 60 == 0) return minutes / 60 + " h";
        return minutes + " min";
    }
}
