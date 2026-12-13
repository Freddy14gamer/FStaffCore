package com.freddyold.fstaffcore.ranks;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Mantiene las mismas reglas de entrada aunque cambie el proveedor de rangos. */
public final class RankEditPolicy {
    public enum Category { ALL, STAFF, SANCTIONS, INVESTIGATION, MANAGEMENT, OTHER, ASSIGNED }
    private RankEditPolicy() { }
    public static String name(String input) {
        String name = input.trim().toLowerCase(Locale.ROOT);
        if (!name.matches("[a-z0-9_-]{1,32}")) throw new IllegalArgumentException("name");
        return name;
    }
    public static String permission(String input) {
        String node = input.trim().toLowerCase(Locale.ROOT);
        if (node.length() > 128 || !node.matches("\\*|[a-z0-9_-]+(?:\\.[a-z0-9_-]+)*(?:\\.\\*)?")) throw new IllegalArgumentException("permission");
        return node;
    }
    public static String prefix(String input) {
        if (input.length() > 128 || input.indexOf('\0') >= 0 || input.indexOf('\n') >= 0 || input.indexOf('\r') >= 0) throw new IllegalArgumentException("prefix");
        return input.equals("\"\"") ? "" : input;
    }
    public static int weight(String input) {
        int weight = Integer.parseInt(input.trim());
        if (weight < 0 || weight > 1000000) throw new IllegalArgumentException("weight");
        return weight;
    }
    public static boolean sensitive(String node) {
        return node.equals("*") || node.endsWith(".*") || node.contains("bypass")
                || List.of("fstaffmode.ranks", "fstaffmode.config", "fstaffmode.trainee", "fstaffmode.admin").contains(node);
    }
    public static Category category(String node) {
        if (!node.startsWith("fstaffmode.")) return Category.OTHER;
        String key = node.substring("fstaffmode.".length());
        if (List.of("ban", "mute", "kick", "unban", "unmute", "banip", "sanction", "sanciones", "note", "notas", "history").stream().anyMatch(key::startsWith)) return Category.SANCTIONS;
        if (List.of("freeze", "analy", "invsee", "esp", "investig", "supervis", "report").stream().anyMatch(key::startsWith)) return Category.INVESTIGATION;
        if (List.of("ranks", "config", "diagnostic", "promote", "demote", "bypass", "admin", "trainee", "auditlog").stream().anyMatch(key::startsWith)) return Category.MANAGEMENT;
        return Category.STAFF;
    }
    public static List<String> entries(List<String> known, List<String> assigned, Category category, String query) {
        String search = query.toLowerCase(Locale.ROOT);
        return Stream.concat(known.stream(), assigned.stream()).distinct().sorted()
                .filter(node -> category == Category.ALL || category == Category.ASSIGNED && assigned.contains(node) || category(node) == category)
                .filter(node -> node.toLowerCase(Locale.ROOT).contains(search)).toList();
    }
}
