package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.GuiFrame;
import com.freddyold.fstaffcore.util.ItemBuilder;
import com.freddyold.fstaffcore.util.SafeMessage;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.meta.SkullMeta;
import net.kyori.adventure.text.minimessage.MiniMessage;
import java.util.ArrayList;
import java.util.List;

/** Un centro de operaciones personal, con herramientas visibles segun el permiso vigente. */
public final class PanelGUI {
    private PanelGUI() { }

    public static void openMain(FStaffCore plugin, Player staff) {
        if (!StaffAuthorization.canView(staff, "fstaffmode.use")) return;
        PanelGUIHolder holder = new PanelGUIHolder(staff);
        String title = plugin.getConfig().getString("gui.panel.title", "");
        if (title.isBlank()) title = plugin.lang().text(staff, "dashboard.title");
        Inventory inventory = Bukkit.createInventory(holder, 54, MiniMessage.miniMessage().deserialize(
                SafeMessage.format(title, "player", staff.getName(), "version", plugin.getDescription().getVersion())));
        holder.setInventory(inventory);
        refresh(plugin, holder);
        staff.openInventory(inventory);
    }

    static void refresh(FStaffCore plugin, PanelGUIHolder holder) {
        Player staff = holder.staff();
        Inventory next = Bukkit.createInventory(holder, 54);
        holder.actions.clear();
        var profileLore = new ArrayList<String>(List.of(
                plugin.lang().text(staff, "dashboard.version", "version", plugin.getDescription().getVersion()),
                plugin.lang().text(staff, plugin.staffMode().isInStaffMode(staff) ? "dashboard.staff-on" : "dashboard.staff-off"),
                plugin.lang().text(staff, plugin.vanish().isVanished(staff) ? "dashboard.hidden" : "dashboard.visible")));
        profileLore.addAll(com.freddyold.fstaffcore.easteregg.FreddyoldEasterEgg.profileLore(plugin, staff));
        var head = ItemBuilder.of(Material.PLAYER_HEAD, plugin.lang().text(staff, "dashboard.profile", "player", staff.getName()), profileLore.toArray(String[]::new));
        if (head.getItemMeta() instanceof SkullMeta meta) { meta.setOwningPlayer(staff); head.setItemMeta(meta); }
        next.setItem(4, head);
        for (PanelAction action : PanelAction.values()) {
            String path = "gui.panel.buttons." + action.key;
            if (!StaffAuthorization.canView(staff, action.permission) || !plugin.getConfig().getBoolean(path + ".enabled", true)
                    || (!action.readOnly() && staff.hasPermission("fstaffmode.trainee"))) continue;
            int slot = plugin.getConfig().getInt(path + ".slot", action.slot);
            if (slot < 9 || slot > 44 || slot % 9 == 0 || slot % 9 == 8 || holder.actions.containsKey(slot)) continue;
            Material material = Material.matchMaterial(plugin.getConfig().getString(path + ".material", action.material.name()));
            if (material == null || !material.isItem() || material.isAir()) material = action.material;
            boolean active = switch (action) {
                case VANISH -> plugin.vanish().isVanished(staff);
                case SUPERVANISH -> plugin.vanish().isSuperVanished(staff);
                case ESP -> plugin.esp().isEnabled(staff);
                case BUILD -> plugin.buildMode().isEnabled(staff);
                default -> false;
            };
            String name = plugin.getConfig().getString(path + ".name", "");
            if (name.isBlank()) name = plugin.lang().text(staff, "dashboard.buttons." + action.key + ".name");
            List<String> configuredLore = plugin.getConfig().getStringList(path + ".lore");
            var lore = new ArrayList<String>(configuredLore.isEmpty()
                    ? plugin.lang().lines(staff, "dashboard.buttons." + action.key + ".lore") : configuredLore);
            if (action == PanelAction.VANISH || action == PanelAction.SUPERVANISH || action == PanelAction.ESP || action == PanelAction.BUILD) {
                lore.add(plugin.lang().text(staff, active ? "dashboard.switch-on" : "dashboard.switch-off"));
                lore.add(plugin.lang().text(staff, "dashboard.toggle-hint"));
            } else lore.add(plugin.lang().text(staff, "dashboard.open-hint"));
            String[] values = {"player", staff.getName(), "version", plugin.getDescription().getVersion()};
            var stack = ItemBuilder.of(material, SafeMessage.format(name, values),
                    lore.stream().map(line -> SafeMessage.format(line, values)).toArray(String[]::new));
            if (active && action==PanelAction.VANISH && material==Material.GRAY_DYE) stack.setType(Material.LIME_DYE);
            if (active && plugin.getConfig().getBoolean("gui.theme.glow-active", true)) ItemBuilder.glow(stack);
            next.setItem(slot, stack); holder.actions.put(slot, action);
        }
        var effects = plugin.menuEffects();
        if (effects.motionAllowed()) {
            next.setItem(47, ItemBuilder.of(effects.moving(staff) ? Material.GLOW_INK_SAC : Material.INK_SAC,
                    plugin.lang().text(staff, "suite.motion"),
                    plugin.lang().text(staff, effects.moving(staff) ? "dashboard.switch-on" : "dashboard.switch-off"),
                    plugin.lang().text(staff, "suite.session")));
        }
        if (effects.soundsAllowed()) {
            next.setItem(51, ItemBuilder.of(effects.audible(staff) ? Material.NOTE_BLOCK : Material.GRAY_DYE,
                    plugin.lang().text(staff, "suite.sounds"),
                    plugin.lang().text(staff, effects.audible(staff) ? "dashboard.switch-on" : "dashboard.switch-off"),
                    plugin.lang().text(staff, "suite.session")));
        }
        next.setItem(2, ItemBuilder.of(Material.COMPASS, plugin.lang().text(staff,"suite.presence"),
                plugin.lang().text(staff,"suite.visible","count",String.valueOf(staff.getServer().getOnlinePlayers()
                        .stream().filter(other -> staff!=other && staff.canSee(other)).count())),
                plugin.lang().text(staff,"suite.ping","ms",String.valueOf(staff.getPing()))));
        next.setItem(6, ItemBuilder.of(Material.MAP, plugin.lang().text(staff,"suite.access"),
                plugin.lang().text(staff,"suite.actions","count",String.valueOf(holder.actions.size())),
                plugin.lang().text(staff,staff.hasPermission("fstaffmode.trainee") ? "suite.trainee" : "suite.staff")));
        next.setItem(49, ItemBuilder.of(Material.CLOCK, plugin.lang().text(staff, "dashboard.refresh"),
                plugin.lang().text(staff, "dashboard.refresh-hint")));
        next.setItem(53, ItemBuilder.of(Material.BARRIER, plugin.lang().text(staff, "dashboard.close")));
        GuiFrame.apply(next);
        for (int slot = 0; slot < 54; slot++)
            if (!java.util.Objects.equals(next.getItem(slot), holder.getInventory().getItem(slot)))
                holder.getInventory().setItem(slot, next.getItem(slot));
    }
}
