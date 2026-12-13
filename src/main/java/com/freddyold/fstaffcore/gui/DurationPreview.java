package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Locale;

/** La hora se calcula al dibujar. El plazo real empieza al aplicar el cambio. */
final class DurationPreview {
    private static final DateTimeFormatter UTC =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.ROOT).withZone(ZoneOffset.UTC);

    private DurationPreview() {}

    static boolean valid(long now, long duration) {
        return duration > 0 && now <= Long.MAX_VALUE - duration;
    }

    static String estimate(long now, long duration) {
        if (!valid(now, duration)) throw new IllegalArgumentException("Duración fuera del calendario");
        return UTC.format(Instant.ofEpochMilli(now + duration));
    }

    static String expiry(FStaffCore plugin, Player player, long now, long duration) {
        if (!valid(now, duration)) return plugin.lang().text(player, "sanctions.invalid-duration");
        return plugin.lang().text(player, "sanction-review.expiry", "time", estimate(now, duration));
    }

    static ItemStack choice(FStaffCore plugin, Player player, String label, long now, long duration,
                            boolean selected, String hint) {
        if (!valid(now, duration)) return ItemBuilder.of(Material.BARRIER,
                plugin.lang().text(player, "sanctions.invalid-duration"));
        var lore = new ArrayList<String>();
        if (selected) lore.add(plugin.lang().text(player, "sanction-review.selected"));
        lore.add(expiry(plugin, player, now, duration));
        lore.add(hint);
        ItemStack choice = ItemBuilder.of(selected ? Material.LIME_DYE : Material.CLOCK,
                "<gold>" + ItemBuilder.escape(label) + "</gold>", lore.toArray(String[]::new));
        return selected && plugin.getConfig().getBoolean("gui.theme.glow-active", true)
                ? ItemBuilder.glow(choice) : choice;
    }
}
