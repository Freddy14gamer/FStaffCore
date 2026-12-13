package com.freddyold.fstaffcore.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;

/**
 * Small helper to build a named+lored ItemStack in one line. Used by every
 * GUI (sanctions, and future dashboard/config screens) so item creation
 * looks the same everywhere instead of each screen writing its own version.
 */
public final class ItemBuilder {

    private static final java.lang.reflect.Method GLINT_OVERRIDE = glintOverride();

    private static java.lang.reflect.Method glintOverride() {
        try { return ItemMeta.class.getMethod("setEnchantmentGlintOverride", Boolean.class); }
        catch (NoSuchMethodException ignored) { return null; }
    }

    private ItemBuilder() {
    }

    /** Escapa texto que viene de jugadores o de la base de datos antes de mostrarlo. */
    public static String escape(String text) {
        return MiniMessage.miniMessage().escapeTags(text == null ? "" : text);
    }

    /** El brillo marca la seleccion, sin mostrar un encantamiento en el lore. */
    public static ItemStack glow(ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return stack;
        try {
            if (GLINT_OVERRIDE != null) GLINT_OVERRIDE.invoke(meta, true);
            else {
                var enchantment = Registry.ENCHANTMENT.get(NamespacedKey.minecraft("unbreaking"));
                if (enchantment != null) meta.addEnchant(enchantment, 1, true);
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("No se pudo aplicar el brillo del menu.", error);
        }
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        stack.setItemMeta(meta);
        return stack;
    }

    public static ItemStack of(Material material, String miniMessageName, String... loreLines) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            MiniMessage mm = MiniMessage.miniMessage();
            meta.displayName(mm.deserialize(miniMessageName).decoration(TextDecoration.ITALIC, false));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            if (loreLines.length > 0) {
                var lines = new ArrayList<Component>();
                for (String line : loreLines) {
                    var styled = mm.deserialize("<gray>" + line + "</gray>").decoration(TextDecoration.ITALIC, false);
                    LoreLines.append(lines, styled);
                }
                meta.lore(lines);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
