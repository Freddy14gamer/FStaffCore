package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.HistoryEntry;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.ClickType;

/** Cada clic se resuelve contra el registro mostrado, nunca contra el texto del objeto. */
public final class PlayerHistoryGUIListener implements Listener {
    private final FStaffCore plugin;
    public PlayerHistoryGUIListener(FStaffCore plugin) { this.plugin = plugin; }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof UnifiedHistoryHolder h)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || player != h.viewer || !UnifiedHistoryGUI.visible(h)) return;
        if (!StaffAuthorization.canView(player, "fstaffmode.logs")) { close(h); return; }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54 || (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT)) return;
        if (slot == 53) { close(h); return; }
        if (h.busy) return;
        long now = System.nanoTime();
        if (h.lastClick != 0 && now - h.lastClick < plugin.getConfig().getLong("gui.click-cooldown-ms", 250) * 1_000_000L) return;
        h.lastClick = now;
        if (h.failed) {
            if (slot == 22 || slot == HistoryNavigation.REFRESH) reload(h);
            return;
        }
        switch (h.stage) {
            case LIST, FILTER -> browse(h, slot, event.isRightClick());
            case DETAIL -> {
                if (slot == 45) { h.stage = UnifiedHistoryHolder.Stage.LIST; reload(h); }
                else if ((slot == 30 || slot == 32) && h.actionsVisible) askReason(h, slot == 30);
                else {
                    int index = HistoryNavigation.neighbor(slot, h.selectedIndex, h.total);
                    if (index >= 0) show(h, index);
                }
            }
            case CONFIRM -> {
                if (slot == 45 || slot == 32) {
                    h.actionReason = null;
                    h.stage = UnifiedHistoryHolder.Stage.DETAIL;
                    UnifiedHistoryGUI.details(plugin, h);
                } else if (slot == 30 && h.actionsVisible) confirm(h);
            }
        }
    }

    private void browse(UnifiedHistoryHolder h, int slot, boolean right) {
        boolean filter = h.stage == UnifiedHistoryHolder.Stage.FILTER;
        int page = filter ? h.reasonPage : h.page;
        int destination = HistoryNavigation.destination(slot, page, filter ? h.reasonPages : h.pages);
        if (destination != page) {
            if (filter) h.reasonPage = destination;
            else h.page = destination;
        } else if (slot == HistoryNavigation.REFRESH) {
            UnifiedHistoryGUI.snapshot(plugin, h);
        } else if (slot == UnifiedHistoryGUI.PERIOD) {
            h.period = h.period.next();
            h.newFilter();
        } else if (slot == UnifiedHistoryGUI.ACTIVE) {
            h.activeOnly = !h.activeOnly;
            h.newFilter();
        } else if (slot == UnifiedHistoryGUI.SORT) {
            h.oldestFirst = !h.oldestFirst;
            h.newFilter();
        } else if (slot == 8 && right && h.filtered()) {
            h.resetFilters();
            h.stage = UnifiedHistoryHolder.Stage.LIST;
        } else if (filter) {
            if (slot == 45 || slot == 8 || slot == 15) h.stage = UnifiedHistoryHolder.Stage.LIST;
            else if (slot >= 10 && slot <= 14) {
                h.chooseCategory(slot == 10 ? null : HistoryEntry.Kind.values()[slot - 11]);
            } else if (slot == 16 || h.reasons.containsKey(slot)) {
                h.reason = h.reasons.get(slot);
                h.page = 0;
                h.stage = UnifiedHistoryHolder.Stage.LIST;
            } else return;
        } else {
            int tab = HistoryNavigation.TABS.indexOf(slot);
            if (slot == 8 || slot == UnifiedHistoryGUI.SUMMARY) h.stage = UnifiedHistoryHolder.Stage.FILTER;
            else if (slot == UnifiedHistoryGUI.REPORTS) {
                nextTick(() -> {
                    if (!UnifiedHistoryGUI.visible(h) || !StaffAuthorization.canView(h.viewer, "fstaffmode.logs")
                            || !StaffAuthorization.canView(h.viewer,"fstaffmode.use")) return;
                    String name = h.target.getName();
                    ReportGUI.openForTarget(plugin, h.viewer, h.target.getUniqueId(),
                            name == null ? h.target.getUniqueId().toString().substring(0,8) : name, () -> {
                                if (!StaffAuthorization.canView(h.viewer, "fstaffmode.logs")) return;
                                h.viewer.openInventory(h.inventory);
                                UnifiedHistoryGUI.resume(plugin, h);
                                reload(h);
                            });
                });
                return;
            } else if (slot == UnifiedHistoryGUI.JUMP && !h.readOnly) { jump(h); return; }
            else if (tab >= 0) h.chooseCategory(tab == 0 ? null : HistoryEntry.Kind.values()[tab - 1]);
            else if (slot == 45) {
                nextTick(() -> {
                    if (!UnifiedHistoryGUI.visible(h) || !StaffAuthorization.canView(h.viewer, "fstaffmode.logs")) return;
                    if (h.returnToReports != null) h.returnToReports.run();
                    else if (h.readOnly) PlayerHistoryGUI.open(plugin, h.viewer, h.target);
                    else if (StaffAuthorization.canView(h.viewer, "fstaffmode.use")) PanelGUI.openMain(plugin, h.viewer);
                });
                return;
            } else {
                if (h.entries.containsKey(slot)) show(h, HistoryNavigation.absolute(h.page, slot));
                return;
            }
        }
        reload(h);
    }

    private void jump(UnifiedHistoryHolder h) {
        h.busy = true;
        int revision = ++h.revision;
        nextTick(() -> {
            h.busy = false;
            if (!UnifiedHistoryGUI.visible(h) || !StaffAuthorization.canView(h.viewer, "fstaffmode.logs")) return;
            h.viewer.closeInventory();
            if (!GuiChatReturn.isPersonalInventory(h.viewer.getOpenInventory().getType())) return;
            plugin.lang().send(h.viewer, "history-review.jump-prompt");
            // This is read-only, including for trainees who already may view this history.
            plugin.chatInput().request(h.viewer, input -> {
                if (h.revision != revision || !StaffAuthorization.canView(h.viewer, "fstaffmode.logs")
                        || !GuiChatReturn.isPersonalInventory(h.viewer.getOpenInventory().getType())) return;
                var key = UnifiedHistoryHolder.EntryKey.parse(input);
                h.viewer.openInventory(h.inventory);
                if (!UnifiedHistoryGUI.visible(h)) return;
                UnifiedHistoryGUI.resume(plugin, h);
                if (key == null) {
                    String value = input.strip();
                    if (!value.equalsIgnoreCase("cancel") && !value.equalsIgnoreCase("cancelar"))
                        plugin.lang().send(h.viewer, "history-review.jump-invalid");
                    reload(h);
                    return;
                }
                h.busy = true;
                plugin.storage().lookupHistoryEntry(h.target.getUniqueId().toString(), key.kind(), key.id(), result -> {
                    h.busy = false;
                    if (h.revision != revision || !UnifiedHistoryGUI.visible(h)) return;
                    if (!StaffAuthorization.canView(h.viewer, "fstaffmode.logs")) {
                        h.viewer.closeInventory(); return;
                    }
                    if (result == null || result.isEmpty()) {
                        plugin.lang().send(h.viewer, result == null ? "history-review.load-error" : "history-review.jump-missing");
                        reload(h);
                        return;
                    }
                    h.select(result.get(), -1);
                    UnifiedHistoryGUI.details(plugin, h);
                });
            });
        });
    }

    private void show(UnifiedHistoryHolder h, int index) {
        int page = HistoryNavigation.pageOf(index);
        if (page != h.page) {
            h.page = page; h.pendingIndex = index;
            h.stage = UnifiedHistoryHolder.Stage.LIST;
            reload(h);
            return;
        }
        if (!h.entries.containsKey(HistoryNavigation.slotOf(index))) return;
        h.select(index);
        h.revision++; h.busy = true;
        nextTick(() -> {
            h.busy = false;
            if (UnifiedHistoryGUI.visible(h)) UnifiedHistoryGUI.details(plugin, h);
        });
    }

    private boolean validate(UnifiedHistoryHolder h) {
        if (UnifiedHistoryGUI.canAct(plugin, h)) return true;
        plugin.lang().send(h.viewer, UnifiedHistoryGUI.canManage(plugin, h) ? "history.stale" : "general.no-permission");
        h.actionReason = null;
        h.stage = UnifiedHistoryHolder.Stage.LIST;
        reload(h);
        return false;
    }

    private void confirm(UnifiedHistoryHolder h) {
        if (!validate(h) || h.actionReason == null) return;
        h.busy = true; h.actionsVisible = false;
        plugin.sanctions().changeFromHistory(h.viewer, h.selected, h.actionReason, h.revoke, saved -> {
            h.busy = false;
            if (!UnifiedHistoryGUI.visible(h)) return;
            if (saved && !h.revoke && h.reason != null && !h.reason.equals(h.actionReason)) {
                // El motivo antiguo excluiría precisamente la fila que acaba de cambiar.
                h.reason = null;
                h.page = h.reasonPage = 0;
                plugin.lang().send(h.viewer, "history-review.filter-cleared");
            }
            h.actionReason = null; h.stage = UnifiedHistoryHolder.Stage.LIST;
            reload(h);
        });
    }

    private void askReason(UnifiedHistoryHolder h, boolean revoke) {
        h.revoke = revoke; h.busy = true; h.revision++;
        nextTick(() -> {
            h.busy = false;
            if (!UnifiedHistoryGUI.visible(h) || !validate(h)) return;
            h.viewer.closeInventory();
            plugin.lang().send(h.viewer, revoke ? "history.write-revoke-reason" : "history.write-edit-reason");
            plugin.chatInput().requestAuthorized(h.viewer, "fstaffmode.history.manage", message -> {
                if (!UnifiedHistoryGUI.canManage(plugin, h) || !GuiChatReturn.isPersonalInventory(h.viewer.getOpenInventory().getType())) return;
                String reason = message.trim();
                h.stage = UnifiedHistoryHolder.Stage.DETAIL;
                if (reason.equalsIgnoreCase("cancel") || reason.equalsIgnoreCase("cancelar")) {
                    h.actionReason = null;
                } else if (reason.isBlank() || reason.length() > 256) {
                    plugin.lang().send(h.viewer, "history.invalid-reason");
                } else {
                    h.actionReason = reason;
                    h.stage = UnifiedHistoryHolder.Stage.CONFIRM;
                }
                h.viewer.openInventory(h.inventory);
                if (!UnifiedHistoryGUI.visible(h)) return;
                UnifiedHistoryGUI.resume(plugin, h);
                UnifiedHistoryGUI.details(plugin, h);
            });
        });
    }

    private void close(UnifiedHistoryHolder h) {
        h.revision++;
        nextTick(() -> { if (UnifiedHistoryGUI.visible(h)) h.viewer.closeInventory(); });
    }

    private void reload(UnifiedHistoryHolder holder) {
        holder.revision++;
        UnifiedHistoryGUI.load(plugin, holder, () -> { });
    }
    private void nextTick(Runnable action) { plugin.getServer().getScheduler().runTask(plugin, action); }
}
