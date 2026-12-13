package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.reports.ReportManager;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import static com.freddyold.fstaffcore.gui.SubmitReportGUI.*;

public final class SubmitReportListener implements Listener {
    private final FStaffCore plugin;
    public SubmitReportListener(FStaffCore plugin) { this.plugin = plugin; }

    @EventHandler public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof SubmitReportGUI h)) return;
        event.setCancelled(true);
        int slot = event.getRawSlot();
        if (h.busy || event.getWhoClicked() != h.viewer || event.getClick() != ClickType.LEFT
                || slot < 0 || slot >= h.getInventory().getSize()) return;
        if (slot != BACK && slot != CLOSE && (h.reason == null
                ? slot != CUSTOM && !h.choices.containsKey(slot) : slot != SEND)) return;
        long now = System.nanoTime();
        if (h.lastClick != 0 && now - h.lastClick < plugin.getConfig().getLong("gui.click-cooldown-ms", 250) * 1_000_000L) return;
        h.lastClick = now;
        h.busy = true;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!StaffAuthorization.sameSession(h.viewer)
                    || h.viewer.getOpenInventory().getTopInventory() != h.getInventory()) return;
            if (slot == CLOSE || !plugin.reports().ready(h.viewer)) { h.viewer.closeInventory(); return; }
            if (slot == BACK && h.reason == null) { SubmitReportGUI.select(plugin, h.viewer); return; }
            if (!plugin.reports().available(h.viewer, h.target)) { h.viewer.closeInventory(); return; }
            if (slot == SEND) {
                h.viewer.closeInventory();
                plugin.reports().submit(h.viewer, h.target, h.reason);
                return;
            }
            if (slot == CUSTOM) { prompt(h); return; }
            h.reason = slot == BACK ? null : ReportManager.normalize(h.choices.get(slot));
            if (slot != BACK && h.reason == null) plugin.lang().send(h.viewer, "submit-report.invalid");
            h.render();
            h.busy = false;
        });
    }

    private void prompt(SubmitReportGUI h) {
        h.viewer.closeInventory();
        if (!StaffAuthorization.sameSession(h.viewer)
                || !GuiChatReturn.isPersonalInventory(h.viewer.getOpenInventory().getType())) return;
        plugin.lang().send(h.viewer, "submit-report.input");
        plugin.chatInput().request(h.viewer, input -> {
            if (!GuiChatReturn.isPersonalInventory(h.viewer.getOpenInventory().getType())
                    || !plugin.reports().ready(h.viewer) || !plugin.reports().available(h.viewer, h.target)) return;
            String value = input.strip();
            if (!value.equalsIgnoreCase("cancel") && !value.equalsIgnoreCase("cancelar")) {
                h.reason = ReportManager.normalize(input);
                if (h.reason == null) plugin.lang().send(h.viewer, "submit-report.invalid");
            }
            h.busy = false;
            h.render();
            h.viewer.openInventory(h.getInventory());
        });
    }
}
