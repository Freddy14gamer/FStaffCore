package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.util.ItemBuilder;
import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Una copia de solo lectura; actualizar no abre ni modifica el inventario real. */
public final class InvseeGUI {

    private InvseeGUI() {
    }

    public static void open(Player staff, Player target) {
        open(staff, target, null);
    }

    public static void open(Player staff, Player target, Runnable back) {
        if (!StaffAuthorization.canView(staff, "fstaffmode.invsee") || !StaffAuthorization.sameSession(target) || !staff.canSee(target)) return;
        var plugin = FStaffCore.getInstance();
        InvseeGUIHolder holder = new InvseeGUIHolder(staff);
        holder.target = target;
        holder.back = back;
        Inventory inv = Bukkit.createInventory(holder, 54,
                plugin.lang().component(staff, "inventory-menu.title", "player", target.getName()));
        holder.setInventory(inv);
        refresh(holder);
        staff.openInventory(inv);
    }

    static void refresh(InvseeGUIHolder holder) {
        Player staff = holder.viewer(), target = holder.target; var plugin = FStaffCore.getInstance();
        if (!StaffAuthorization.canView(staff, "fstaffmode.invsee") || !StaffAuthorization.sameSession(target) || !staff.canSee(target)) { staff.closeInventory(); return; }
        Inventory inv = holder.getInventory();
        Inventory next = Bukkit.createInventory(holder, 54);

        ItemStack[] contents = target.getInventory().getContents();
        for (int i = 0; i < contents.length && i < 36; i++) {
            if (contents[i] != null) {
                next.setItem(i, contents[i].clone());
            }
        }

        ItemStack[] armor = target.getInventory().getArmorContents();
        for (int i = 0; i < armor.length; i++) {
            if (armor[i] != null) {
                next.setItem(36 + i, armor[i].clone());
            }
        }
        ItemStack offhand = target.getInventory().getItemInOffHand();
        if (offhand != null && offhand.getType() != Material.AIR) {
            next.setItem(40, offhand.clone());
        }

        next.setItem(42, ItemBuilder.of(Material.CLOCK, plugin.lang().text(staff, "inventory-menu.refresh")));
        next.setItem(45, ItemBuilder.of(Material.ARROW, plugin.lang().text(staff, holder.back==null ? "inventory-menu.back" : "suite.back-inbox")));
        next.setItem(49, ItemBuilder.of(Material.BOOK, plugin.lang().text(staff, "inventory-menu.info", "player", target.getName()),
                plugin.lang().text(staff, "inventory-menu.snapshot"), plugin.lang().text(staff, "inventory-menu.layout")));
        next.setItem(53, ItemBuilder.of(Material.BARRIER, plugin.lang().text(staff, "dashboard.close")));
        com.freddyold.fstaffcore.util.GuiFrame.footer(next);
        for (int slot = 0; slot < 54; slot++) if (!java.util.Objects.equals(next.getItem(slot), inv.getItem(slot))) inv.setItem(slot, next.getItem(slot));
    }
}
