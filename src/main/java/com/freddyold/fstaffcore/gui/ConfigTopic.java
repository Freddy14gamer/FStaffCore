package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.config.ConfigSetting;
import org.bukkit.Material;
import java.util.List;

/** Cada tarjeta lleva a una tarea pequena, no a una lista de claves tecnicas. */
public record ConfigTopic(String key, Material icon, String prefix, boolean branch) {
    public boolean contains(ConfigSetting setting) {
        return setting.path().equals(prefix) || setting.path().startsWith(prefix + ".");
    }
    private static ConfigTopic topic(String key, Material icon, String prefix) {
        return new ConfigTopic(key, icon, prefix, false);
    }
    public static List<ConfigTopic> topics(ConfigCategory category, String branch) {
        if (category == null) return List.of();
        if (category == ConfigCategory.MENUS && branch.equals("panel")) {
            return java.util.Arrays.stream(PanelAction.values())
                    .map(a -> topic("panel-" + a.key, a.material, "gui.panel.buttons." + a.key)).toList();
        }
        return switch (category) {
            case MENUS -> List.of(topic("appearance", Material.PAINTING, "gui.theme"),
                    topic("refresh", Material.CLOCK, "gui.auto-refresh"),
                    topic("history", Material.ENDER_CHEST, "gui.history"),
                    topic("clicks", Material.REPEATER, "gui.click-cooldown-ms"),
                    topic("panel-title", Material.NAME_TAG, "gui.panel.title"),
                    new ConfigTopic("panel", Material.CHEST, "gui.panel.buttons", true));
            case FREEZE -> List.of(topic("freeze-rules", Material.ICE, "freeze"),
                    topic("disconnect", Material.BARRIER, "freeze.disconnect-ban"),
                    topic("freeze-chat", Material.WRITABLE_BOOK, "freeze-chat"),
                    topic("scoreboard", Material.PAPER, "freeze-scoreboard"),
                    topic("undo", Material.RECOVERY_COMPASS, "undo"));
            case ANALYZER -> List.of(topic("checks", Material.SPYGLASS, "analyzer.checks"),
                    topic("sampling", Material.CLOCK, "analyzer"));
            case KIT -> java.util.stream.Stream.concat(
                    java.util.stream.Stream.of(topic("kit-lock", Material.IRON_DOOR, "kit.lock-inventory")),
                    java.util.stream.Stream.of("teleport-compass", "freeze", "random-tp-head", "vanish-dye", "build-axe", "analyzer", "invsee-chest")
                            .map(key -> topic("kit-" + key, kitIcon(key), "kit.items." + key))).toList();
            case VISUAL -> List.of(topic("investigation", Material.SPYGLASS, "investigation"), topic("esp", Material.ENDER_EYE, "esp"));
            case EASTER_EGG -> branch.equals("author-advanced")
                    ? List.of(topic("cosmetics-main", Material.PLAYER_HEAD, "easter-egg"),
                              topic("cosmetics-effects", Material.NOTE_BLOCK, "easter-egg"),
                              topic("cosmetics-style", Material.PAINTING, "easter-egg"))
                    : List.of(new ConfigTopic("author-advanced", Material.WRITABLE_BOOK, "easter-egg", true));
            default -> List.of();
        };
    }
    public boolean accepts(ConfigSetting setting) {
        if (!contains(setting)) return false;
        if (key.equals("freeze-rules")) return !setting.path().startsWith("freeze.disconnect-ban.");
        if (key.equals("sampling")) return !setting.path().startsWith("analyzer.checks.");
        if (key.startsWith("cosmetics-")) {
            if (!setting.path().startsWith("easter-egg.freddyold-")) return false;
            String suffix = setting.path().substring("easter-egg.freddyold-".length());
            return switch (key) {
                case "cosmetics-main" -> List.of("enabled", "chat-message", "join-welcome", "profile-badge", "secret-phrases").contains(suffix);
                case "cosmetics-effects" -> List.of("actionbar", "title", "sound-enabled", "particles-enabled").contains(suffix);
                default -> List.of("particle", "sound", "console-whisper").contains(suffix);
            };
        }
        return true;
    }
    private static Material kitIcon(String key) {
        return switch (key) {
            case "teleport-compass" -> Material.COMPASS;
            case "freeze" -> Material.ICE;
            case "random-tp-head" -> Material.PLAYER_HEAD;
            case "vanish-dye" -> Material.ENDER_EYE;
            case "build-axe" -> Material.WOODEN_AXE;
            case "analyzer" -> Material.CLOCK;
            default -> Material.CHEST;
        };
    }
}
