package com.freddyold.fstaffcore.util;

import com.freddyold.fstaffcore.FStaffCore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.ParsingException;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import java.util.List;

/** Presenta el arranque en un solo bloque, sin repetir el prefijo del logger. */
public final class StartupBanner {
    private StartupBanner() { }

    public static void show(FStaffCore plugin, long elapsedMillis, boolean placeholders) {
        List<String> lines = plugin.getConfig().getStringList("console.startup-banner");
        if (lines.isEmpty()) lines = List.of("<green>FStaffCore <white>v{version} <green>ACTIVO <gray>({startup_ms} ms)");
        for (Component line : render(lines, plugin.getConfig().getBoolean("console.colors", true),
                "version", plugin.getDescription().getVersion(), "server", plugin.getServer().getName(),
                "minecraft", plugin.getServer().getBukkitVersion(), "java", Integer.toString(Runtime.version().feature()),
                "storage", "SQLite", "ranks", plugin.ranks().provider().providerName(),
                "placeholderapi", placeholders ? "Conectado" : "No instalado / desactivado",
                "startup_ms", Long.toString(elapsedMillis))) plugin.getServer().getConsoleSender().sendMessage(line);
    }

    static List<Component> render(List<String> lines, boolean colors, String... values) {
        var mm = MiniMessage.miniMessage();
        return lines.stream().map(line -> {
            Component formatted;
            try { formatted = mm.deserialize(SafeMessage.format(line, values)); }
            catch (ParsingException error) {
                return Component.text("FStaffCore | Formato invalido en console.startup-banner; revisa esa linea del config.");
            }
            return colors ? formatted : Component.text(PlainTextComponentSerializer.plainText().serialize(formatted));
        }).toList();
    }
}
