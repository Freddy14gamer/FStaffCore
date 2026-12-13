package com.freddyold.fstaffcore.staff;

import com.freddyold.fstaffcore.FStaffCore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Builds and hands out the FStaff hotbar kit. Every item's hotbar slot is
 * read from config.yml (kit.items.<name>.slot) instead of hardcoded here -
 * config.yml already declared a "slot" field per item from the start, but
 * earlier versions of this class ignored it and hardcoded positions
 * anyway, so changing it in config.yml never actually did anything. Fixed
 * so the layout is genuinely configurable, not just decorative.
 *
 * Every item built here also gets a persistent-data tag (KIT_ITEM_KEY) so
 * other code (see StaffModeRestrictionListener's drop handling) can tell
 * "this is one of our tools" apart from a real item a build-mode staff
 * member is legitimately carrying, without guessing off material+name.
 */
public final class StaffKit {

    public static final String KIT_ITEM_TAG = "kit_item";

    private StaffKit() {
    }

    public static void give(FStaffCore plugin, Player player) {
        MiniMessage mm = MiniMessage.miniMessage();
        var config = plugin.getConfig();

        if (config.getBoolean("kit.items.teleport-compass.enabled", true)) {
            player.getInventory().setItem(slot(plugin, "teleport-compass", 0),
                    item(plugin, "teleport", Material.COMPASS, mm.deserialize("<gold><bold>Teletransporte</bold></gold>"),
                            "Clic derecho sobre un bloque para teletransportarte ahí."));
        }

        if (config.getBoolean("kit.items.freeze.enabled", true)) {
            player.getInventory().setItem(slot(plugin, "freeze", 1),
                    item(plugin, "freeze", Material.ICE, mm.deserialize("<aqua><bold>Freeze</bold></aqua>"),
                            "Clic derecho sobre un jugador para congelarlo o descongelarlo."));
        }

        if (config.getBoolean("kit.items.random-tp-head.enabled", true)) {
            player.getInventory().setItem(slot(plugin, "random-tp-head", 2),
                    item(plugin, "random-tp", Material.PLAYER_HEAD, mm.deserialize("<light_purple><bold>TP Aleatorio</bold></light_purple>"),
                            "Clic para teletransportarte a un jugador al azar."));
        }

        if (config.getBoolean("kit.items.vanish-dye.enabled", true)) {
            player.getInventory().setItem(vanishSlot(plugin), vanishDye(plugin, plugin.vanish().isVanished(player)));
        }

        if (config.getBoolean("kit.items.build-axe.enabled", true)) {
            player.getInventory().setItem(slot(plugin, "build-axe", 6),
                    worldEditAxe(plugin));
        }

        if (config.getBoolean("kit.items.analyzer.enabled", true)) {
            player.getInventory().setItem(slot(plugin, "analyzer", 7),
                    item(plugin, "analyzer", Material.CLOCK, mm.deserialize("<yellow><bold>Analizador</bold></yellow>"),
                            "Clic derecho sobre un jugador para correr los 6 chequeos."));
        }

        if (config.getBoolean("kit.items.invsee-chest.enabled", true)) {
            player.getInventory().setItem(slot(plugin, "invsee-chest", 8),
                    item(plugin, "invsee", Material.CHEST, mm.deserialize("<white><bold>Ver Inventario</bold></white>"),
                            "Clic derecho sobre un jugador para ver su inventario (solo lectura)."));
        }
    }

    /** VanishManager needs this exact slot to refresh the item after a toggle, without re-deriving it. */
    public static int vanishSlot(FStaffCore plugin) {
        return slot(plugin, "vanish-dye", 4);
    }

    private static int slot(FStaffCore plugin, String itemKey, int fallback) {
        int configured = plugin.getConfig().getInt("kit.items." + itemKey + ".slot", fallback);
        return configured >= 0 && configured <= 8 ? configured : fallback;
    }

    public static ItemStack vanishDye(FStaffCore plugin, boolean isVanished) {
        Material fallback = isVanished ? Material.LIME_DYE : Material.GRAY_DYE;
        Material configured = Material.matchMaterial(plugin.getConfig().getString(isVanished ? "vanish.dye-color-on" : "vanish.dye-color-off", fallback.name()));
        Material color = configured != null && configured.isItem() && !configured.isAir() ? configured : fallback;
        MiniMessage mm = MiniMessage.miniMessage();
        String state = isVanished ? "<green>activado" : "<gray>desactivado";
        return item(plugin, "vanish", color, mm.deserialize("<white><bold>Vanish: " + state + "</bold></white>"),
                "Clic para alternar tu visibilidad.");
    }

    /** True if this ItemStack is one of the plugin's own kit tools, not a real item the player is carrying. */
    public static boolean isKitItem(FStaffCore plugin, ItemStack stack) {
        if (stack == null || stack.getItemMeta() == null) {
            return false;
        }
        var key = new NamespacedKey(plugin, KIT_ITEM_TAG);
        return stack.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public static String tool(FStaffCore plugin, ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return "";
        String value = stack.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(plugin, "kit_tool"), PersistentDataType.STRING);
        return value == null ? "" : value;
    }

    private static ItemStack item(FStaffCore plugin, String tool, Material material, Component name, String lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(name.decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "kit_tool"), PersistentDataType.STRING, tool);
            meta.lore(java.util.List.of(MiniMessage.miniMessage().deserialize("<gray>" + lore + "</gray>")));
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, KIT_ITEM_TAG), PersistentDataType.BYTE, (byte) 1);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /** Hacha neutra para WorldEdit: sin nombre ni acciones propias del plugin. */
    private static ItemStack worldEditAxe(FStaffCore plugin) {
        ItemStack stack = new ItemStack(Material.WOODEN_AXE);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.lore(java.util.List.of(MiniMessage.miniMessage().deserialize(
                    "<gray>WorldEdit - herramienta de seleccion</gray>")));
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, KIT_ITEM_TAG),
                    PersistentDataType.BYTE, (byte) 1);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
