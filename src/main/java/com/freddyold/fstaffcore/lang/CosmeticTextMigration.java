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
        boolean changed = false;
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
}
