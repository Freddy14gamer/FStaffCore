package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerHideEntityEvent;

/** Una selección queda vinculada a la cabeza y a la sesión mostradas en pantalla. */
public final class GenericPlayerSelectorListener implements Listener {

    @EventHandler public void onHide(PlayerHideEntityEvent event) {
        var top = event.getPlayer().getOpenInventory().getTopInventory();
        if (!(top.getHolder() instanceof GenericPlayerSelectorHolder h)
                || h.viewer() != event.getPlayer() || top != h.getInventory()) return;
        // No muevas otra cabeza a la misma posición mientras alguien está haciendo clic.
        for (int i = 0; i < 28; i++) {
            int slot = GuiPage.slot(i);
            if (event.getEntity() == h.at(slot)) top.setItem(slot, null);
        }
    }

    @EventHandler public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof GenericPlayerSelectorHolder h)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player viewer) || viewer != h.viewer()
                || !StaffAuthorization.sameSession(viewer) || viewer.getOpenInventory().getTopInventory() != h.getInventory()) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54 || h.submitted) return;
        var plugin = FStaffCore.getInstance();
        if (slot == 53 || !GenericPlayerSelector.allowed(h)) {
            queue(plugin, h, viewer::closeInventory);
            return;
        }
        boolean right = event.getClick() == ClickType.RIGHT;
        if (event.getClick() != ClickType.LEFT && !(right && slot == 2)) return;
        long now = System.nanoTime();
        if (h.lastClick != 0 && now - h.lastClick < plugin.getConfig().getLong("gui.click-cooldown-ms", 250) * 1_000_000L) return;
        h.lastClick = now;
        if (slot == 45 && h.onCancel() != null) {
            queue(plugin, h, () -> {
                viewer.closeInventory();
                if (GenericPlayerSelector.allowed(h) && GuiChatReturn.isPersonalInventory(viewer.getOpenInventory().getType()))
                    h.onCancel().run();
            });
            return;
        }
        var page = GuiPage.of(h.candidates().size(), h.page);
        if (slot == 2 && !right) { queue(plugin, h, () -> search(plugin, h)); return; }
        if (slot == 2) { h.search = ""; h.page = 0; }
        else if (slot == 4) { h.descending = !h.descending; h.page = 0; }
        else if (slot == 6 && !h.publicView) { h.sameWorld = !h.sameWorld; h.page = 0; }
        else if (slot == 48 && h.page > 0) h.page--;
        else if (slot == 50 && h.page + 1 < page.pages()) h.page++;
        else if (slot == 22 && h.candidates().isEmpty()) { h.search = ""; h.sameWorld = false; h.page = 0; }
        else if (slot != 49) {
            Player shown = h.at(slot);
            if (shown == null) return;
            if (!GenericPlayerSelector.eligible(h, shown) || !GenericPlayerSelector.represents(event.getCurrentItem(), shown)) {
                stale(plugin, h); return;
            }
            queue(plugin, h, () -> {
                if (shown != h.at(slot) || !GenericPlayerSelector.eligible(h, shown)
                        || !GenericPlayerSelector.represents(h.getInventory().getItem(slot), shown)) {
                    stale(plugin, h); return;
                }
                h.onSelect().accept(shown);
                // Una acción cancelada por su propio permiso no deja bloqueado el selector.
                if (viewer.getOpenInventory().getTopInventory() == h.getInventory()) h.submitted = false;
            });
            return;
        }
        GenericPlayerSelector.render(h);
    }

    private void stale(FStaffCore plugin, GenericPlayerSelectorHolder h) {
        h.submitted = false;
        plugin.lang().send(h.viewer(), "player-picker.stale");
        GenericPlayerSelector.render(h);
    }

    private void search(FStaffCore plugin, GenericPlayerSelectorHolder h) {
        Player viewer = h.viewer();
        viewer.closeInventory();
        if (!GuiChatReturn.isPersonalInventory(viewer.getOpenInventory().getType()) || !GenericPlayerSelector.allowed(h)) return;
        plugin.lang().send(viewer, "player-picker.prompt");
        plugin.chatInput().request(viewer, input -> {
            if (!GuiChatReturn.isPersonalInventory(viewer.getOpenInventory().getType()) || !GenericPlayerSelector.allowed(h)) return;
            String value = input.strip();
            if (!value.equalsIgnoreCase("cancel") && !value.equalsIgnoreCase("cancelar")) {
                if (value.isBlank() || value.length() > 32 || value.codePoints().anyMatch(Character::isISOControl)) {
                    plugin.lang().send(viewer, "player-picker.invalid");
                } else {
                    h.search = value;
                    h.page = 0;
                }
            }
            GenericPlayerSelector.show(h);
        });
    }

    private void queue(FStaffCore plugin, GenericPlayerSelectorHolder h, Runnable action) {
        h.submitted = true;
        var original = h.getInventory();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!StaffAuthorization.sameSession(h.viewer()) || h.getInventory() != original
                    || h.viewer().getOpenInventory().getTopInventory() != original) return;
            if (!GenericPlayerSelector.allowed(h)) { h.viewer().closeInventory(); return; }
            action.run();
        });
    }
}
