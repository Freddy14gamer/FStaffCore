package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Locale;

/** La elección regresa a la revisión del rango. Nunca modifica permisos directamente. */
public final class DurationPickerListener implements Listener {
    private final FStaffCore plugin;
    public DurationPickerListener(FStaffCore plugin) { this.plugin = plugin; }

    @EventHandler public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof DurationPickerHolder h)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player viewer) || viewer != h.viewer()
                || viewer.getOpenInventory().getTopInventory() != h.getInventory()) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54 || event.getClick() != ClickType.LEFT || h.submitted) return;
        long now = System.nanoTime();
        if (h.lastClick != 0 && now - h.lastClick < plugin.getConfig().getLong("gui.click-cooldown-ms", 250) * 1_000_000L) return;
        h.lastClick = now;
        if (slot != 53 && !(slot == 45 && h.onCancel != null) && slot != 49 && slot != 51
                && slot != 48 && slot != 50 && !h.entries.containsKey(slot)) return;
        h.submitted = true;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!StaffAuthorization.sameSession(viewer) || viewer.getOpenInventory().getTopInventory() != h.getInventory()) return;
            if (!StaffAuthorization.canExecute(viewer, "fstaffmode.ranks")) { viewer.closeInventory(); return; }
            if (slot == 53 || slot == 45) {
                viewer.closeInventory();
                if (slot == 45 && StaffAuthorization.canExecute(viewer, "fstaffmode.ranks")
                        && GuiChatReturn.isPersonalInventory(viewer.getOpenInventory().getType())) h.onCancel.run();
            } else if (slot == 48 || slot == 50) {
                h.submitted = false;
                if (slot == 48 && h.page > 0) h.page--;
                else if (slot == 50 && h.page + 1 < h.pages) h.page++;
                else return;
                DurationPicker.render(plugin, h);
            } else if (slot == 51) prompt(h);
            else if (slot == 49) h.onPick().accept(null);
            else if (!pick(h, h.entries.get(slot))) h.submitted = false;
        });
    }

    private boolean pick(DurationPickerHolder h, String label) {
        long duration;
        try {
            duration = plugin.sanctions().parseDurationMillis(label);
            if (!DurationPreview.valid(System.currentTimeMillis(), duration)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException invalid) {
            plugin.lang().send(h.viewer(), "sanctions.invalid-duration");
            return false;
        }
        h.onPick().accept(duration);
        return true;
    }

    private void prompt(DurationPickerHolder h) {
        Player viewer = h.viewer();
        viewer.closeInventory();
        if (!StaffAuthorization.canExecute(viewer, "fstaffmode.ranks")
                || !GuiChatReturn.isPersonalInventory(viewer.getOpenInventory().getType())) return;
        plugin.lang().send(viewer, "sanctions.write-duration-in-chat");
        plugin.lang().send(viewer, "sanction-review.cancel-input");
        plugin.chatInput().requestAuthorized(viewer, "fstaffmode.ranks", input -> {
            if (!GuiChatReturn.isPersonalInventory(viewer.getOpenInventory().getType())) return;
            String label = input.strip().toLowerCase(Locale.ROOT);
            if (label.equals("cancel") || label.equals("cancelar") || !pick(h, label)) {
                h.submitted = false;
                DurationPicker.render(plugin, h);
                viewer.openInventory(h.getInventory());
            }
        });
    }
}
