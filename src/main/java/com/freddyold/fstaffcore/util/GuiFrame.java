package com.freddyold.fstaffcore.util;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import net.kyori.adventure.text.Component;

/** Solo los elementos marcados como marco pueden recibir fotogramas. */
public final class GuiFrame {
    private static final NamespacedKey BASE = NamespacedKey.fromString("fstaffcore:frame");
    private GuiFrame() {}

    public static Material theme(String key, Material fallback) {
        var plugin = FStaffCore.getInstance();
        if (plugin == null) return fallback;
        var value = Material.matchMaterial(plugin.getConfig().getString("gui.theme."+key, fallback.name()));
        return value == null || !value.isItem() || value.isAir() ? fallback : value;
    }

    public static void apply(Inventory inventory) {
        apply(inventory, theme("frame-material",Material.BLACK_STAINED_GLASS_PANE));
    }

    public static void apply(Inventory inventory, Material material) {
        int size = inventory.getSize();
        var accent = theme("accent-material", Material.CYAN_STAINED_GLASS_PANE);
        var plain = pane(material,material);
        var corner = pane(accent,accent);
        for (int slot : perimeter(size)) {
            if (inventory.getItem(slot) != null) continue;
            boolean anchored = (slot % 9 == 0 || slot % 9 == 8) && slot / 9 % 2 == 0;
            inventory.setItem(slot, anchored ? corner : plain);
        }
    }

    /** Rellena únicamente los huecos de la barra de navegación en las copias de inventario. */
    public static void footer(Inventory inv) {
        var base = theme("frame-material",Material.BLACK_STAINED_GLASS_PANE);
        var glass = pane(base,base);
        for (int i=inv.getSize()-9; i<inv.getSize(); i++)
            if (inv.getItem(i)==null) inv.setItem(i,glass);
    }

    public static boolean isDecoration(ItemStack item) {
        return item != null && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer()
                .has(BASE, PersistentDataType.STRING);
    }

    public static boolean sameBase(ItemStack first, ItemStack second) {
        if (!isDecoration(first) || !isDecoration(second)) return false;
        return java.util.Objects.equals(
                first.getItemMeta().getPersistentDataContainer().get(BASE, PersistentDataType.STRING),
                second.getItemMeta().getPersistentDataContainer().get(BASE, PersistentDataType.STRING));
    }

    public static int[] perimeter(int size) {
        if (size < 18 || size > 54 || size%9 != 0) throw new IllegalArgumentException("Invalid inventory size");
        int[] slots = new int[18+2*(size/9-2)];
        int i=0;
        for (int x=0;x<9;x++) slots[i++]=x;
        for (int s=17;s<size-9;s+=9) slots[i++]=s;
        for (int x=size-1;x>=size-9;x--) slots[i++]=x;
        for (int s=size-18;s>=9;s-=9) slots[i++]=s;
        return slots;
    }

    /** Un fotograma solo cambia la cabeza y la cola de los dos pulsos. */
    public static void paint(Inventory inventory, int slot, Material tint) {
        var item = inventory.getItem(slot);
        if (!isDecoration(item)) return;
        var stored = item.getItemMeta().getPersistentDataContainer().get(BASE,PersistentDataType.STRING);
        Material base = Material.getMaterial(stored);
        if (base == null || !base.isItem() || base.isAir()) return;
        Material desired = tint == null ? base : tint;
        if (item.getType() != desired) inventory.setItem(slot,pane(desired,base));
    }

    private static ItemStack pane(Material material, Material base) {
        var pane = new ItemStack(material);
        var meta = pane.getItemMeta();
        meta.displayName(Component.text(" "));
        meta.getPersistentDataContainer().set(BASE,PersistentDataType.STRING,base.name());
        pane.setItemMeta(meta);
        return pane;
    }
}
