package com.freddyold.fstaffcore.config;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import java.util.Arrays;
import java.util.List;

/** El tipo de dato decide el control; no hace falta escribir true o false en el chat. */
public final class ConfigControl {
    public enum Type { TOGGLE, NUMBER, CHOICE, POSITION, TEXT, LIST, RECORDS }
    private static final java.util.Map<String, List<String>> CHOICES = new java.util.concurrent.ConcurrentHashMap<>();
    private ConfigControl() { }

    public static Type type(ConfigSetting setting) {
        if (setting.path().endsWith(".slot")) return Type.POSITION;
        return switch (setting.kind()) {
            case BOOLEAN -> Type.TOGGLE;
            case INTEGER, DECIMAL -> Type.NUMBER;
            case LIST -> Type.LIST;
            case RECORDS -> Type.RECORDS;
            case TEXT -> isChoice(setting.path()) ? Type.CHOICE : Type.TEXT;
        };
    }

    private static boolean isChoice(String path) {
        return path.endsWith("material") || path.startsWith("vanish.dye-") || path.contains("sound")
                || path.endsWith("particle") || path.equals("freeze-chat.mode")
                || path.equals("supervision.daily-summary-channel") || path.equals("general.default-language");
    }

    public static List<String> choices(String path) {
        return CHOICES.computeIfAbsent(path, ConfigControl::buildChoices);
    }
    private static List<String> buildChoices(String path) {
        if (path.equals("freeze-chat.mode")) return List.of("direct", "radius");
        if (path.equals("supervision.daily-summary-channel")) return List.of("staffchat", "console");
        if (path.endsWith("particle")) return Arrays.stream(Particle.values()).filter(p -> p.getDataType() == Void.class).map(Enum::name).sorted().toList();
        if (path.contains("sound")) return Arrays.stream(Sound.values()).map(Enum::name).sorted().toList();
        if (path.endsWith("material") || path.startsWith("vanish.dye-"))
            return Arrays.stream(Material.values()).filter(m -> !m.isAir() && m.isItem() && !m.isLegacy()).map(Enum::name).sorted().toList();
        return List.of();
    }

    public static int step(ConfigSetting setting) {
        if (setting.path().endsWith("interval-ticks")) return 5;
        if (setting.path().equals("gui.click-cooldown-ms")) return 50;
        return 1;
    }

    public static Object adjust(ConfigSetting setting, Number value, int steps) {
        double[] bounds = ConfigurationSchema.range(setting.path());
        double number = Math.max(bounds[0], Math.min(bounds[1], value.doubleValue() + (double) step(setting) * steps));
        if (setting.kind() == ConfigSetting.Kind.INTEGER) return (long) number;
        return number;
    }

    /** Estos cambios afectan privacidad o sanciones y merecen una confirmacion extra. */
    public static boolean needsConfirmation(String path, Object proposed) {
        if (Boolean.TRUE.equals(proposed)) return List.of("general.staff-indicator-public", "freeze.disconnect-ban.enabled", "freeze.disconnect-ban.auto").contains(path);
        return Boolean.FALSE.equals(proposed) && List.of("sanctions.double-confirm-permaban", "kit.lock-inventory", "freeze.block-commands-while-frozen").contains(path);
    }

    public static List<Integer> positions(String path) {
        if (path.startsWith("kit.items.")) return java.util.stream.IntStream.rangeClosed(0, 8).boxed().toList();
        return java.util.stream.IntStream.rangeClosed(9, 44).filter(i -> i % 9 != 0 && i % 9 != 8).boxed().toList();
    }
}
