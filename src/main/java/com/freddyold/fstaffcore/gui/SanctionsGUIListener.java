package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.gui.SanctionGUIHolder.Stage;
import com.freddyold.fstaffcore.sanctions.SanctionType;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import java.util.Locale;

/** Cada clic se resuelve fuera del evento y únicamente en el menú que lo recibió. */
public final class SanctionsGUIListener implements Listener {
    private enum Input { DURATION, INTERNAL, PUBLIC }

    private final FStaffCore plugin;
    public SanctionsGUIListener(FStaffCore plugin) { this.plugin = plugin; }

    @EventHandler public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof SanctionGUIHolder h
                && event.getPlayer() == h.staff && !h.awaitingChat
                && plugin.sanctions().getDraft(h.staff) == h.draft) {
            plugin.sanctions().discardDraft(h.staff);
        }
    }

    @EventHandler public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof SanctionGUIHolder h)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player staff) || staff != h.staff || h.queued
                || staff.getOpenInventory().getTopInventory() != h.inventory) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54 || event.getClick() != ClickType.LEFT) return;
        long now = System.nanoTime();
        if (h.lastClick != 0 && now - h.lastClick < plugin.getConfig().getLong("gui.click-cooldown-ms", 250) * 1_000_000L) return;
        h.lastClick = now;
        h.queued = true;
        Stage expectedStage = h.stage;
        int expectedPage = h.page;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            try {
                if (!StaffAuthorization.sameSession(staff) || staff.getOpenInventory().getTopInventory() != h.inventory) return;
                if (!valid(h)) { staff.closeInventory(); return; }
                if (h.stage == expectedStage && h.page == expectedPage) handle(h, slot);
            } finally { h.queued = false; }
        });
    }

    private void handle(SanctionGUIHolder h, int slot) {
        Player staff = h.staff;
        if (slot == 53) { staff.closeInventory(); return; }
        if (h.previousSteps.containsKey(slot)) {
            h.moveTo(h.previousSteps.get(slot));
            SanctionsGUI.render(plugin, h);
            return;
        }
        if (slot == 45) {
            if (h.stage == Stage.TYPE) {
                if (StaffAuthorization.canView(staff, "fstaffmode.use")) PanelGUI.openMain(plugin, staff);
                else staff.closeInventory();
                return;
            }
            var steps = SanctionFlow.steps(h.draft);
            h.moveTo(steps.get(steps.indexOf(h.stage) - 1));
            SanctionsGUI.render(plugin, h);
            return;
        }
        if (h.stage == Stage.DURATION || h.stage == Stage.REASON) {
            if (slot == 48 && h.page > 0) { h.page--; SanctionsGUI.render(plugin, h); return; }
            if (slot == 50 && h.page + 1 < h.pages) { h.page++; SanctionsGUI.render(plugin, h); return; }
        }
        switch (h.stage) {
            case TYPE -> {
                SanctionType type = switch (slot) {
                    case 20 -> SanctionType.KICK;
                    case 22 -> SanctionType.MUTE;
                    case 24, 31 -> SanctionType.BAN;
                    default -> null;
                };
                if (type == null) return;
                String ip = null;
                if (slot == 31) {
                    ip = address(plugin.getServer().getPlayer(h.draft.targetUuid()));
                    if (ip == null) { plugin.lang().send(staff, "sanction-wizard.no-ip"); return; }
                }
                SanctionFlow.type(h.draft, type, ip);
                h.moveTo(h.draft.needsDurationStep() ? Stage.DURATION : Stage.REASON);
            }
            case DURATION -> {
                if (slot == 51) { prompt(h, Input.DURATION); return; }
                if (slot == 49) { h.draft.permanent(true); h.draft.duration(null, 0); }
                else if (h.durations.containsKey(slot)) {
                    if (!applyDuration(h, h.durations.get(slot))) return;
                } else return;
                h.moveTo(Stage.REASON);
            }
            case REASON -> {
                if (slot == 51) { prompt(h, Input.INTERNAL); return; }
                var reason = h.reasons.get(slot);
                if (reason == null) return;
                h.draft.reason(String.valueOf(reason.get("internal")), String.valueOf(reason.get("public")));
                h.moveTo(Stage.ANNOUNCE);
            }
            case ANNOUNCE -> {
                if (slot == 22) h.draft.announce(!h.draft.announce());
                else if (slot == 24) { prompt(h, Input.PUBLIC); return; }
                else if (slot == SanctionFlow.CONTINUE) h.moveTo(Stage.CONFIRM);
                else return;
            }
            case CONFIRM -> {
                if (slot == SanctionFlow.SUBMIT) submit(h);
                return;
            }
        }
        SanctionsGUI.render(plugin, h);
    }

    private void submit(SanctionGUIHolder h) {
        var draft = h.draft;
        if (!SanctionsGUI.review(plugin, h).equals(h.review)) {
            plugin.lang().send(h.staff, "sanction-review.review-again");
            SanctionsGUI.render(plugin, h);
            return;
        }
        Player target = plugin.getServer().getPlayer(draft.targetUuid());
        if (draft.type() == SanctionType.KICK && (target == null || !target.isOnline())) {
            plugin.lang().send(h.staff, "sanction-review.target-gone");
            h.staff.closeInventory();
            return;
        }
        if (draft.isIpBan() && !draft.ipAddress().equals(address(target))) {
            plugin.lang().send(h.staff, "sanction-review.changed-ip");
            h.staff.closeInventory();
            return;
        }
        plugin.sanctions().confirm(h.staff, draft);
        if (h.staff.getOpenInventory().getTopInventory() == h.inventory) h.staff.closeInventory();
    }

    private String address(Player target) {
        if (target == null || !target.isOnline()) return null;
        var socket = target.getAddress();
        return socket == null || socket.getAddress() == null ? null : socket.getAddress().getHostAddress();
    }

    private boolean valid(SanctionGUIHolder h) {
        return StaffAuthorization.canExecute(h.staff, "fstaffmode.sanciones")
                && plugin.sanctions().getDraft(h.staff) == h.draft;
    }

    private boolean applyDuration(SanctionGUIHolder h, String label) {
        try {
            long millis = plugin.sanctions().parseDurationMillis(label);
            if (!DurationPreview.valid(System.currentTimeMillis(), millis)) throw new IllegalArgumentException();
            h.draft.duration(label, millis);
            h.draft.permanent(false);
            return true;
        } catch (IllegalArgumentException error) {
            plugin.lang().send(h.staff, "sanctions.invalid-duration");
            return false;
        }
    }

    private void prompt(SanctionGUIHolder h, Input field) {
        h.awaitingChat = true;
        h.staff.closeInventory();
        if (!valid(h) || !GuiChatReturn.isPersonalInventory(h.staff.getOpenInventory().getType())) return;
        plugin.lang().send(h.staff, switch (field) {
            case DURATION -> "sanctions.write-duration-in-chat";
            case INTERNAL -> "sanctions.write-reason-in-chat";
            case PUBLIC -> "config-editor.reason-public-prompt";
        });
        if (field != Input.PUBLIC) plugin.lang().send(h.staff, "sanction-review.cancel-input");
        plugin.chatInput().requestAuthorized(h.staff, "fstaffmode.sanciones", input -> {
            if (!valid(h) || !GuiChatReturn.isPersonalInventory(h.staff.getOpenInventory().getType())) return;
            h.awaitingChat = false;
            String value = input.strip();
            if (!value.equalsIgnoreCase("cancel") && !value.equalsIgnoreCase("cancelar")) {
                if (field == Input.DURATION) {
                    if (applyDuration(h, value.toLowerCase(Locale.ROOT))) h.moveTo(Stage.REASON);
                } else if (!value.isBlank() && value.length() <= 256) {
                    if (field == Input.PUBLIC) {
                        h.draft.reason(h.draft.reasonInternal(), value);
                    } else {
                        h.draft.reason(value, plugin.lang().text(h.staff, "sanction-wizard.custom-public"));
                        h.moveTo(Stage.ANNOUNCE);
                    }
                } else plugin.lang().send(h.staff, "sanction-wizard.invalid-reason");
            }
            SanctionsGUI.render(plugin, h);
            h.staff.openInventory(h.inventory);
        });
    }
}
