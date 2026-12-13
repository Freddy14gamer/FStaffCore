package com.freddyold.fstaffcore.easteregg;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** La lista cerrada solo permite efectos cosmeticos y privados. */
public final class EasterEggPlan {
    public enum Effect { MESSAGE, ACTIONBAR, TITLE, SOUND, PARTICLES, CONSOLE_NOTE }
    private static final String ROOT = "easter-egg.freddyold-";
    private static final Pattern NAME = Pattern.compile("(?<![\\p{L}\\p{N}_])freddyold(?![\\p{L}\\p{N}_])", Pattern.CASE_INSENSITIVE);
    public enum Secret { COFFEE, BUG, GG }

    private EasterEggPlan() { }

    public static boolean matchesMention(String text) {
        return text != null && NAME.matcher(text).find();
    }

    /** Las frases exactas evitan sorpresas por conversaciones que no tienen que ver. */
    public static Secret secret(String text) {
        if (text == null) return null;
        return switch (text.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ")) {
            case "freddyold cafe", "freddyold café", "freddyold coffee" -> Secret.COFFEE;
            case "freddyold bug" -> Secret.BUG;
            case "freddyold gg" -> Secret.GG;
            default -> null;
        };
    }

    public static List<Effect> secretEffects(ConfigurationSection config) {
        if (!config.getBoolean(ROOT + "enabled", true) || !config.getBoolean(ROOT + "secret-phrases", true)) return List.of();
        // Estos guinos no necesitan titulos, sonidos ni particulas.
        return effects(config).stream().filter(effect -> effect == Effect.MESSAGE || effect == Effect.ACTIONBAR).toList();
    }

    public static boolean creator(String name) {
        return "Freddyold".equalsIgnoreCase(name);
    }

    public static List<Effect> mention(ConfigurationSection config) {
        return effects(config);
    }

    public static List<Effect> join(ConfigurationSection config, String name) {
        return creator(name) && config.getBoolean(ROOT + "join-welcome", true) ? effects(config) : List.of();
    }

    public static boolean profileEnabled(ConfigurationSection config, String name) {
        return creator(name) && config.getBoolean(ROOT + "enabled", true) && config.getBoolean(ROOT + "profile-badge", true);
    }

    private static List<Effect> effects(ConfigurationSection config) {
        if (!config.getBoolean(ROOT + "enabled", true)) return List.of();
        var effects = new ArrayList<Effect>();
        if (config.getBoolean(ROOT + "chat-message", true)) effects.add(Effect.MESSAGE);
        if (config.getBoolean(ROOT + "actionbar", true)) effects.add(Effect.ACTIONBAR);
        if (config.getBoolean(ROOT + "title", true)) effects.add(Effect.TITLE);
        if (config.getBoolean(ROOT + "sound-enabled", true)) effects.add(Effect.SOUND);
        if (config.getBoolean(ROOT + "particles-enabled", false)) effects.add(Effect.PARTICLES);
        if (config.getBoolean(ROOT + "console-whisper", false)) effects.add(Effect.CONSOLE_NOTE);
        return List.copyOf(effects);
    }
}
