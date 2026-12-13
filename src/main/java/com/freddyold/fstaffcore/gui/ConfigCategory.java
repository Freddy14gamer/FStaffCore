package com.freddyold.fstaffcore.gui;

import org.bukkit.Material;

/** Agrupa los ajustes sin esconder opciones que no sean interruptores. */
public enum ConfigCategory {
    GENERAL(Material.COMPASS), MENUS(Material.PAINTING), CONSOLE(Material.PAPER),
    VANISH(Material.ENDER_EYE), FREEZE(Material.ICE), ANALYZER(Material.CLOCK),
    SUPERVISION(Material.WRITTEN_BOOK), SANCTIONS(Material.BOOK), KIT(Material.CHEST),
    INTEGRATIONS(Material.COMPARATOR), VISUAL(Material.BLAZE_POWDER),
    REPORTS(Material.BELL), EASTER_EGG(Material.TOTEM_OF_UNDYING);

    public final Material icon;
    ConfigCategory(Material icon) { this.icon = icon; }
    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    public static ConfigCategory forPath(String path) {
        return switch (path.split("\\.")[0]) {
            case "gui" -> MENUS;
            case "console" -> CONSOLE;
            case "vanish" -> VANISH;
            case "freeze", "freeze-chat", "freeze-scoreboard", "undo" -> FREEZE;
            case "analyzer" -> ANALYZER;
            case "supervision" -> SUPERVISION;
            case "sanctions" -> SANCTIONS;
            case "kit" -> KIT;
            case "integrations", "metrics" -> INTEGRATIONS;
            case "investigation", "esp" -> VISUAL;
            case "reports" -> REPORTS;
            case "easter-egg" -> EASTER_EGG;
            default -> GENERAL;
        };
    }
}
