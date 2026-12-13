package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.ranks.RankEditPolicy;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Consumer;

/** Revisa sesion, identidad y permiso antes de cada cambio, incluso al volver del chat. */
public final class RankGUIListener implements Listener {
    private final FStaffCore plugin;
    public RankGUIListener(FStaffCore plugin) { this.plugin = plugin; }

    @EventHandler public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof RankGUIHolder h)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player staff) || staff != h.staff || staff.getOpenInventory().getTopInventory() != h.inventory) return;
        if (!StaffAuthorization.canView(staff, "fstaffmode.ranks")) { staff.closeInventory(); return; }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54 || !AdminMenu.accepts(event.getClick())) return;
        long now = System.nanoTime();
        if (now - h.lastClick < plugin.getConfig().getLong("gui.click-cooldown-ms", 250) * 1_000_000L) return;
        h.lastClick = now;
        if (slot == 53) { h.inputToken++; staff.closeInventory(); return; }
        if (h.busy) return;
        if (slot == 45) { back(h); return; }
        if (h.rankName != null && !exists(h)) { missing(h); return; }
        if (h.stage == RankGUIHolder.Stage.LIST || h.stage == RankGUIHolder.Stage.PERMISSIONS || h.stage == RankGUIHolder.Stage.PERMISSION_PICKER) {
            if (slot == 48 && h.page > 0) { h.page--; RankGUI.render(plugin, h); return; }
            if (slot == 50 && h.page + 1 < h.pages) { h.page++; RankGUI.render(plugin, h); return; }
            if (slot == 49) { RankGUI.render(plugin, h); return; }
            if (slot == 52) {
                if (event.isRightClick()) {
                    h.search = ""; h.page = 0; h.sensitiveOnly = false; h.filter = RankEditPolicy.Category.ALL;
                    RankGUI.render(plugin, h); return;
                }
                request(h, "search-prompt", false, input -> { if (!cancelled(input)) { h.search = input.trim(); h.page = 0; } reopen(h); }); return;
            }
        }
        switch (h.stage) {
            case LIST -> {
                if (slot == 46 && write(h)) create(h);
                else if (slot == 51 && write(h)) assign(h, false);
                else if (h.entries.containsKey(slot)) {
                    h.enterRank(h.entries.get(slot), false);
                    if (!exists(h)) { missing(h); return; } RankGUI.render(plugin, h);
                }
            }
            case EDIT -> {
                if (slot == 24) { h.stage = RankGUIHolder.Stage.PERMISSIONS; RankGUI.render(plugin, h); return; }
                if (!List.of(20, 21, 22, 23, 30, 31, 32).contains(slot) || !write(h)) return;
                if (slot == 20) {
                    String expected = h.expectedPrefix;
                    request(h, "prefix-prompt", true, input -> {
                        if (cancelled(input)) { reopen(h); return; }
                        try {
                            String prefix = RankEditPolicy.prefix(input);
                            if (!exists(h) || !java.util.Objects.equals(expected, plugin.ranks().provider(h.staff).getRankPrefix(h.rankName))) { conflict(h); reopen(h); return; }
                            change(h, "RANK_PREFIX", h.rankName, done -> plugin.ranks().provider(h.staff).setPrefix(h.rankName, prefix, done), () -> { });
                            reopen(h);
                        } catch (IllegalArgumentException error) { invalid(h, "prefix"); reopen(h); }
                    });
                } else if (slot == 21 || slot == 23) {
                    int step = event.isRightClick() ? 10 : 1;
                    setWeight(h, Math.max(0, Math.min(1000000, h.expectedWeight + (slot == 21 ? -step : step))));
                } else if (slot == 22) {
                    int expected = h.expectedWeight;
                    request(h, "weight-prompt", true, input -> {
                        if (cancelled(input)) { reopen(h); return; }
                        try { h.expectedWeight = expected; setWeight(h, RankEditPolicy.weight(input)); reopen(h); }
                        catch (IllegalArgumentException error) { invalid(h, "weight"); reopen(h); }
                    });
                } else if (slot == 30) assign(h, true);
                else if (slot == 31) assignSelf(h);
                else if (slot == 32) {
                    snapshot(h); h.action = RankGUIHolder.Action.DELETE; h.node = null; h.targetName = null;
                    h.returnStage = h.stage; h.stage = RankGUIHolder.Stage.CONFIRM; RankGUI.render(plugin, h);
                }
            }
            case PERMISSIONS, PERMISSION_PICKER -> {
                if (slot == 8) { h.stage = RankGUIHolder.Stage.FILTER; RankGUI.render(plugin, h); }
                else if (slot == 47) { h.sensitiveOnly = !h.sensitiveOnly; h.page = 0; RankGUI.render(plugin, h); }
                else if (slot == 51 && write(h)) request(h, "permission-prompt", true, input -> {
                    if (!cancelled(input)) {
                        try { proposePermission(h, RankEditPolicy.permission(input), false, true); }
                        catch (IllegalArgumentException error) { invalid(h, "permission"); }
                    }
                    reopen(h);
                });
                else if (h.entries.containsKey(slot) && write(h)) proposePermission(h, h.entries.get(slot), h.permissionValues.get(slot), false);
            }
            case FILTER -> {
                if (h.categories.containsKey(slot)) { h.filter = h.categories.get(slot); h.page = 0; h.stage = RankGUIHolder.Stage.PERMISSIONS; RankGUI.render(plugin, h); }
            }
            case CONFIRM -> { if (slot == 40 && event.isLeftClick() && write(h)) confirm(h); }
        }
    }

    private void create(RankGUIHolder h) {
        request(h, "name-prompt", true, input -> {
            if (cancelled(input)) { reopen(h); return; }
            try {
                String name = RankEditPolicy.name(input);
                if (plugin.ranks().provider(h.staff).listRankNames().stream().anyMatch(n -> n.equalsIgnoreCase(name))) { message(h, "duplicate"); reopen(h); return; }
                change(h, "RANK_CREATE", name, (done, failed) -> plugin.ranks().provider(h.staff).createRank(name, done, failed), () -> {
                    h.enterRank(name, true);
                });
                reopen(h);
            } catch (IllegalArgumentException error) { invalid(h, "name"); reopen(h); }
        });
    }

    private void setWeight(RankGUIHolder h, int value) {
        if (!exists(h) || h.expectedWeight != plugin.ranks().provider(h.staff).getRankWeight(h.rankName)) { conflict(h); RankGUI.render(plugin, h); return; }
        if (value == h.expectedWeight) return;
        change(h, "RANK_WEIGHT", h.rankName, done -> plugin.ranks().provider(h.staff).setWeight(h.rankName, value, done), () -> { });
    }

    private void proposePermission(RankGUIHolder h, String node, boolean displayed, boolean custom) {
        if (!exists(h)) { missing(h); return; }
        boolean actual = plugin.ranks().provider(h.staff).getRankPermissions(h.rankName).contains(node);
        if (custom && actual) { message(h, "already-assigned"); return; }
        if (!custom && actual != displayed) { conflict(h); RankGUI.render(plugin, h); return; }
        h.node = node; h.expectedAssigned = actual; h.action = RankGUIHolder.Action.PERMISSION; h.targetName = null;
        h.returnStage = RankGUIHolder.Stage.PERMISSIONS;
        if (RankEditPolicy.sensitive(node) || custom) { h.stage = RankGUIHolder.Stage.CONFIRM; RankGUI.render(plugin, h); }
        else confirm(h);
    }

    private void confirm(RankGUIHolder h) {
        switch (h.action) {
            case DELETE -> {
                var provider = plugin.ranks().provider(h.staff);
                if (!exists(h) || !java.util.Objects.equals(h.expectedPrefix, provider.getRankPrefix(h.rankName))
                        || h.expectedWeight != provider.getRankWeight(h.rankName)
                        || !new TreeSet<>(h.expectedPermissions).equals(new TreeSet<>(provider.getRankPermissions(h.rankName)))) { conflict(h); h.stage = RankGUIHolder.Stage.EDIT; RankGUI.render(plugin, h); return; }
                String rank = h.rankName;
                change(h, "RANK_DELETE", rank, done -> provider.deleteRank(rank, done), h::returnToList);
            }
            case PERMISSION -> {
                String node = h.node; boolean remove = h.expectedAssigned;
                var provider = plugin.ranks().provider(h.staff);
                if (!exists(h) || provider.getRankPermissions(h.rankName).contains(node) != remove) { conflict(h); h.stage = RankGUIHolder.Stage.PERMISSIONS; RankGUI.render(plugin, h); return; }
                change(h, remove ? "RANK_PERMISSION_REMOVE" : "RANK_PERMISSION_ADD", h.rankName + " " + node,
                        done -> { if (remove) provider.removePermission(h.rankName, node, done); else provider.addPermission(h.rankName, node, done); },
                        () -> h.stage = RankGUIHolder.Stage.PERMISSIONS);
            }
            case ASSIGN_RANK, ASSIGN_PERMISSION -> {
                Player target = plugin.getServer().getPlayer(h.targetUuid);
                if (target == null || !h.staff.canSee(target) || h.action == RankGUIHolder.Action.ASSIGN_RANK && !exists(h)) { message(h, "target-gone"); h.stage = h.returnStage; RankGUI.render(plugin, h); return; }
                boolean rank = h.action == RankGUIHolder.Action.ASSIGN_RANK;
                String value = rank ? h.rankName : h.node; var uuid = h.targetUuid; String name = h.targetName; Long duration = h.duration;
                var destination = h.returnStage;
                change(h, rank ? "RANK_ASSIGN" : "PERMISSION_ASSIGN", value, done -> {
                    var provider = plugin.ranks().provider(h.staff);
                    if (rank) provider.assignPlayerToRank(uuid, name, value, duration, done);
                    else provider.assignPlayerPermission(uuid, name, value, duration, done);
                }, () -> {
                    if (StaffAuthorization.canView(h.staff, "fstaffmode.ranks")) plugin.lang().send(h.staff, rank ? "ranks.player-assigned" : "ranks.permission-assigned", "player", name, rank ? "rank" : "permission", value);
                    h.stage = destination; h.targetName = null;
                });
            }
        }
    }

    private void assign(RankGUIHolder h, boolean rank) {
        long token = ++h.inputToken; h.returnStage = h.stage;
        next(h, () -> GenericPlayerSelector.open(h.staff, RankGUI.text(plugin, h, "select-player"), target -> {
            if (!continuation(h, token) || rank && !exists(h)) return;
            h.targetUuid = target.getUniqueId(); h.targetName = target.getName(); h.node = null;
            if (rank) pickDuration(h, token, true);
            else request(h, "permission-prompt", true, input -> {
                if (cancelled(input)) { h.targetName = null; reopen(h); return; }
                try { h.node = RankEditPolicy.permission(input); pickDuration(h, h.inputToken, false); }
                catch (IllegalArgumentException error) { invalid(h, "permission"); reopen(h); }
            });
        }, () -> { if (continuation(h, token)) reopen(h); }));
    }

    private void assignSelf(RankGUIHolder h) {
        if (!write(h) || !exists(h)) return;
        long token = ++h.inputToken; h.returnStage = h.stage;
        h.targetUuid = h.staff.getUniqueId(); h.targetName = h.staff.getName(); h.node = null;
        next(h, () -> pickDuration(h, token, true));
    }

    private void pickDuration(RankGUIHolder h, long token, boolean rank) {
        DurationPicker.open(plugin, h.staff, "", duration -> {
            if (!continuation(h, token)) return;
            h.duration = duration; h.action = rank ? RankGUIHolder.Action.ASSIGN_RANK : RankGUIHolder.Action.ASSIGN_PERMISSION;
            h.stage = RankGUIHolder.Stage.CONFIRM; reopen(h);
        }, () -> { if (continuation(h, token)) { h.targetName = null; reopen(h); } });
    }

    /** El bloqueo dura hasta que el proveedor confirme, no solo hasta el siguiente tick. */
    private void change(RankGUIHolder h, String action, String detail, Consumer<Runnable> operation, Runnable after) {
        change(h, action, detail, (done, failed) -> operation.accept(done), after);
    }

    @FunctionalInterface private interface RankOperation {
        void start(Runnable done, Consumer<Throwable> failed);
    }

    private void change(RankGUIHolder h, String action, String detail, RankOperation operation, Runnable after) {
        if (!write(h) || h.busy) return;
        h.busy = true; h.lastOperationFailed = false; long token = ++h.operation; RankGUI.render(plugin, h);
        try {
            operation.start(() -> {
                plugin.storage().logAction(h.staff.getUniqueId().toString(), action.equals("RANK_ASSIGN") || action.equals("PERMISSION_ASSIGN") ? h.targetUuid.toString() : null, action, detail);
                if (token != h.operation) return;
                h.busy = false; after.run();
                if (StaffAuthorization.canView(h.staff, "fstaffmode.ranks") && h.staff.getOpenInventory().getTopInventory() == h.inventory) { message(h, "saved"); RankGUI.render(plugin, h); }
            }, error -> failed(h, token, error));
        } catch (RuntimeException error) {
            failed(h, token, error);
        }
        if (h.busy) plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (h.busy && token == h.operation && StaffAuthorization.canView(h.staff, "fstaffmode.ranks")
                    && h.staff.getOpenInventory().getTopInventory() == h.inventory) message(h, "pending");
        }, 300L);
    }

    private void failed(RankGUIHolder h, long token, Throwable error) {
        if (token != h.operation) return;
        h.busy = false; h.lastOperationFailed = true;
        plugin.getLogger().warning("No se pudo completar la accion del menu de rangos: " + error.getClass().getSimpleName());
        if (StaffAuthorization.canView(h.staff, "fstaffmode.ranks") && h.staff.getOpenInventory().getTopInventory() == h.inventory) {
            message(h, "failed"); RankGUI.render(plugin, h);
        }
    }

    private void snapshot(RankGUIHolder h) {
        var provider = plugin.ranks().provider(h.staff); h.expectedPrefix = provider.getRankPrefix(h.rankName);
        h.expectedWeight = provider.getRankWeight(h.rankName); h.expectedPermissions = List.copyOf(provider.getRankPermissions(h.rankName));
    }
    private void request(RankGUIHolder h, String key, boolean write, Consumer<String> callback) {
        long token = ++h.inputToken; h.staff.closeInventory(); message(h, key);
        plugin.chatInput().request(h.staff, input -> {
            if (token != h.inputToken || !(write ? StaffAuthorization.canExecute(h.staff, "fstaffmode.ranks") : StaffAuthorization.canView(h.staff, "fstaffmode.ranks"))
                    || !GuiChatReturn.isPersonalInventory(h.staff.getOpenInventory().getType())) return;
            callback.accept(input);
        });
    }
    private boolean continuation(RankGUIHolder h, long token) { return token == h.inputToken && StaffAuthorization.canExecute(h.staff, "fstaffmode.ranks"); }
    private void next(RankGUIHolder h, Runnable task) {
        plugin.getServer().getScheduler().runTask(plugin, () -> { if (StaffAuthorization.canView(h.staff, "fstaffmode.ranks") && h.staff.getOpenInventory().getTopInventory() == h.inventory) task.run(); });
    }
    private void reopen(RankGUIHolder h) { if (StaffAuthorization.canView(h.staff, "fstaffmode.ranks")) { RankGUI.render(plugin, h); h.staff.openInventory(h.inventory); } }
    private boolean exists(RankGUIHolder h) { return h.rankName != null && plugin.ranks().provider(h.staff).listRankNames().contains(h.rankName); }
    private void missing(RankGUIHolder h) { message(h, "missing"); h.returnToList(); RankGUI.render(plugin, h); }
    private void conflict(RankGUIHolder h) { message(h, "conflict"); }
    private void invalid(RankGUIHolder h, String field) { message(h, "invalid-" + field); }
    private void message(RankGUIHolder h, String key) { plugin.lang().send(h.staff, "rank-editor." + key); }
    private boolean write(RankGUIHolder h) { if (StaffAuthorization.canExecute(h.staff, "fstaffmode.ranks")) return true; plugin.lang().send(h.staff, "general.no-permission"); return false; }
    private static boolean cancelled(String input) { return input.equalsIgnoreCase("cancel") || input.equalsIgnoreCase("cancelar"); }
    private void back(RankGUIHolder h) {
        h.inputToken++;
        if (h.stage == RankGUIHolder.Stage.LIST) { next(h, () -> PanelGUI.openMain(plugin, h.staff)); return; }
        if (h.stage == RankGUIHolder.Stage.EDIT) {
            h.returnToList(); RankGUI.render(plugin, h); return;
        }
        h.stage = switch (h.stage) {
            case PERMISSIONS, PERMISSION_PICKER -> RankGUIHolder.Stage.EDIT;
            case FILTER -> RankGUIHolder.Stage.PERMISSIONS;
            case CONFIRM -> h.returnStage;
            default -> RankGUIHolder.Stage.LIST;
        };
        h.targetName = null; h.targetUuid = null; h.node = null; h.action = null;
        RankGUI.render(plugin, h);
    }
}
