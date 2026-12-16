package com.freddyold.fstaffcore.lang;

import org.bukkit.configuration.file.YamlConfiguration;
import java.util.List;

/** Cambia solo nuestros textos anteriores; las frases del servidor se respetan. */
final class CosmeticTextMigration {
    private CosmeticTextMigration() { }

    static boolean migrate(String language, YamlConfiguration saved, YamlConfiguration bundled) {
        String[] previous;
        List<String> profile;
        if (language.equals("es")) {
            previous = new String[] {
                "<gold>✦</gold> <white>Encontraste la firma de <gold>Freddyold</gold>.</white><newline><gray>Un agradecimiento privado, sin premios ni permisos.</gray>",
                "<gradient:gold:white><bold>GRACIAS</bold></gradient>", "<gray>Los pequeños detalles también cuentan.</gray>",
                "<gold>✦</gold> <white>Hecho con cariño por Freddyold</white>",
                "<gold>✦</gold> <white>Bienvenido a casa, <gold>Freddyold</gold>.</white><newline><gray>Tu firma sigue aquí. Este saludo solo lo ves tú.</gray>",
                "<gradient:gold:white><bold>BIENVENIDO A CASA</bold></gradient>", "<gray>Otra sesión, nuevas ideas.</gray>",
                "<gold>✦</gold> <white>El taller de Freddyold está listo.</white>"
            };
            profile = List.of("", "<gold>✦ Firma de Freddyold</gold>", "<gray>Distintivo personal · solo cosmético</gray>");
        } else if (language.equals("en")) {
            previous = new String[] {
                "<gold>✦</gold> <white>You found <gold>Freddyold</gold>'s signature.</white><newline><gray>A private thank-you, without rewards or permissions.</gray>",
                "<gradient:gold:white><bold>THANK YOU</bold></gradient>", "<gray>The little details count too.</gray>",
                "<gold>✦</gold> <white>Made with care by Freddyold</white>",
                "<gold>✦</gold> <white>Welcome home, <gold>Freddyold</gold>.</white><newline><gray>Your signature is still here. Only you see this greeting.</gray>",
                "<gradient:gold:white><bold>WELCOME HOME</bold></gradient>", "<gray>Another session, fresh ideas.</gray>",
                "<gold>✦</gold> <white>Freddyold's workshop is ready.</white>"
            };
            profile = List.of("", "<gold>✦ Freddyold signature</gold>", "<gray>Personal badge · purely cosmetic</gray>");
        } else return false;
        String[] keys = {"mention.message", "mention.title", "mention.subtitle", "mention.actionbar",
                "join.message", "join.title", "join.subtitle", "join.actionbar"};
        boolean changed = migrateTemporaryBan(saved, bundled);
        for (String path : List.of("dashboard.title", "inventory-menu.title", "rank-editor.title",
                "rank-editor.select-player", "config-editor.title", "sanction-wizard.title",
                "submit-report.choose", "submit-report.title", "rank-editor.direct-only", "rank-editor.node")) {
            if (!bundled.isString(path) || !saved.isString(path)) continue;
            String updated = bundled.getString(path);
            String old = switch (path) {
                case "rank-editor.title" -> language.equals("es")
                        ? "<dark_aqua><bold>FStaffCore</bold> <dark_gray>| <white>Rangos y permisos"
                        : "<dark_aqua><bold>FStaffCore</bold> <dark_gray>| <white>Ranks and permissions";
                case "rank-editor.direct-only" -> updated.replace("gray", "dark_gray");
                case "rank-editor.node" -> updated.replaceFirst("<gray>", "<dark_gray>").replaceFirst("</gray>", "</dark_gray>");
                default -> updated.replace("| <dark_gray>", "| <white>")
                        .replace("</dark_gray> <dark_gray>", "</dark_gray> <white>")
                        .replace("{player}</dark_gray>", "{player}</white>")
                        .replace("jugador</dark_gray>", "jugador</white>")
                        .replace("player</dark_gray>", "player</white>");
            };
            if (!old.equals(updated) && old.equals(saved.getString(path))) {
                saved.set(path, updated);
                changed = true;
            }
        }
        for (int i = 0; i < keys.length; i++) {
            String key = "easteregg.cosmetics." + keys[i];
            if (previous[i].equals(saved.get(key)) && bundled.contains(key)) {
                saved.set(key, bundled.get(key));
                changed = true;
            }
        }
        String key = "easteregg.cosmetics.profile-lore";
        if (profile.equals(saved.get(key)) && bundled.contains(key)) {
            saved.set(key, bundled.get(key));
            changed = true;
        }
        return changed;
    }
    private static boolean migrateTemporaryBan(YamlConfiguration saved, YamlConfiguration bundled) {
        String key = "sanction-screen.ban-temporary";
        String updated = bundled.getString(key);
        if (updated == null) return false;
        String previous = updated.replaceFirst("(?m)^.*[{]remaining[}].*\\n", "");
        if (updated.equals(previous) || !previous.equals(saved.getString(key))) return false;
        saved.set(key, updated);
        return true;
    }

}
