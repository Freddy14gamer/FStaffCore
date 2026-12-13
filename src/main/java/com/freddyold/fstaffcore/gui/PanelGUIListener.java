package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

/** Los botones llaman a los mismos servicios que los comandos y el kit. */
public final class PanelGUIListener implements Listener {
    private final FStaffCore plugin;
    public PanelGUIListener(FStaffCore plugin) { this.plugin = plugin; }

    @EventHandler public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof PanelGUIHolder h)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player staff) || staff != h.staff()
                || !StaffAuthorization.canView(staff, "fstaffmode.use")
                || staff.getOpenInventory().getTopInventory() != h.getInventory()) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54 || event.getClick()!=org.bukkit.event.inventory.ClickType.LEFT) return;
        long now = System.nanoTime();
        if (now - h.lastClick < plugin.getConfig().getLong("gui.click-cooldown-ms", 250) * 1_000_000L) return;
        h.lastClick = now;
        if (slot == 53) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (StaffAuthorization.sameSession(staff) && staff.getOpenInventory().getTopInventory().getHolder()==h)
                    staff.closeInventory();
            });
            return;
        }
        if ((slot==47 && plugin.menuEffects().motionAllowed()) || (slot==51 && plugin.menuEffects().soundsAllowed())) {
            plugin.menuEffects().toggle(staff,slot==47);
            PanelGUI.refresh(plugin,h);
            return;
        }
        if (slot == 49) { PanelGUI.refresh(plugin, h); return; }
        PanelAction action = h.actions.get(slot);
        if (action == PanelAction.BUILD && !plugin.staffMode().isInStaffMode(staff)) {
            plugin.lang().send(staff,"buildmode.requires-staff");
            return;
        }
        if (action == null || !allowed(staff, action)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (staff.getOpenInventory().getTopInventory() != h.getInventory() || !allowed(staff, action)) return;
            switch (action) {
                case FREEZE -> select(staff, action, target -> {
                    plugin.freeze().toggle(staff, target);
                    plugin.storage().logAction(staff.getUniqueId().toString(), target.getUniqueId().toString(), "FREEZE_TOGGLE", null);
                    PanelGUI.openMain(plugin, staff);
                });
                case ANALYZER -> select(staff, action, target -> { staff.closeInventory(); plugin.analyzer().runAndReport(staff, target); });
                case INVSEE -> select(staff, action, target -> InvseeGUI.open(staff, target));
                case SANCTIONS -> select(staff, action, target -> {
                    plugin.sanctions().startDraft(staff, target); SanctionsGUI.openTypeMenu(plugin, staff);
                });
                case HISTORY -> select(staff, action, target -> PlayerHistoryGUI.open(plugin, staff, target));
                case VANISH -> { plugin.vanish().toggleVanish(staff); PanelGUI.refresh(plugin, h); }
                case SUPERVANISH -> { plugin.vanish().toggleSuperVanish(staff); PanelGUI.refresh(plugin, h); }
                case RANDOMTP -> randomTeleport(staff);
                case ESP -> { boolean state = plugin.esp().toggle(staff); plugin.lang().send(staff, state ? "esp.enabled" : "esp.disabled"); PanelGUI.refresh(plugin, h); }
                case BUILD -> { Boolean state = plugin.buildMode().toggle(staff); if (state != null) plugin.lang().send(staff, state ? "buildmode.enabled" : "buildmode.disabled"); PanelGUI.refresh(plugin, h); }
                case CONFIG -> ConfigGUI.openCategories(plugin, staff);
                case RANKS -> RankGUI.openRankList(plugin, staff);
                case SUPERVISION -> { staff.closeInventory(); plugin.supervision().sendRanking(staff); }
                case REPORTS -> ReportGUI.open(plugin,staff);
                case DIAGNOSTICS -> { staff.closeInventory(); plugin.getServer().dispatchCommand(staff, "fs diagnostics"); }
            }
        });
    }

    private boolean allowed(Player staff, PanelAction action) {
        boolean authorized = action.readOnly() ? StaffAuthorization.canView(staff, action.permission)
                : StaffAuthorization.canExecute(staff, action.permission);
        return authorized && StaffAuthorization.canView(staff,"fstaffmode.use") && (action != PanelAction.BUILD || plugin.staffMode().isInStaffMode(staff))
                && plugin.getConfig().getBoolean("gui.panel.buttons." + action.key + ".enabled", true);
    }
    private void select(Player staff, PanelAction action, java.util.function.Consumer<Player> onSelect) {
        GenericPlayerSelector.open(staff, plugin.lang().text(staff, "dashboard.select-player"), target -> {
            if (allowed(staff, action) && StaffAuthorization.sameSession(target) && staff.canSee(target)) onSelect.accept(target);
        }, () -> PanelGUI.openMain(plugin, staff));
    }
    private void randomTeleport(Player staff) {
        var candidates = plugin.getServer().getOnlinePlayers().stream().filter(p -> p != staff && staff.canSee(p)).toList();
        if (candidates.isEmpty()) { plugin.lang().send(staff, "dashboard.no-players"); return; }
        Player target = candidates.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(candidates.size()));
        staff.closeInventory(); staff.teleport(target.getLocation());
    }
}
