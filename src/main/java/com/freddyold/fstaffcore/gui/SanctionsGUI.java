package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.sanctions.PendingSanction;
import com.freddyold.fstaffcore.sanctions.SanctionType;
import com.freddyold.fstaffcore.util.ItemBuilder;
import com.freddyold.fstaffcore.util.GuiFrame;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import com.freddyold.fstaffcore.gui.SanctionGUIHolder.Stage;

/** Todas las etapas comparten ventana, marco y resumen del borrador. */
public final class SanctionsGUI {
    private SanctionsGUI() { }
    public static void openTypeMenu(FStaffCore plugin, Player staff) { open(plugin, staff, Stage.TYPE); }
    public static void openDurationMenu(FStaffCore plugin, Player staff) { open(plugin, staff, Stage.DURATION); }
    public static void openReasonMenu(FStaffCore plugin, Player staff) { open(plugin, staff, Stage.REASON); }
    public static void openAnnounceMenu(FStaffCore plugin, Player staff) { open(plugin, staff, Stage.ANNOUNCE); }
    public static void openConfirmMenu(FStaffCore plugin, Player staff, PendingSanction draft) {
        if (plugin.sanctions().getDraft(staff) == draft) open(plugin, staff, Stage.CONFIRM);
    }

    private static void open(FStaffCore plugin, Player staff, Stage stage) {
        if (!StaffAuthorization.canExecute(staff, "fstaffmode.sanciones")) return;
        PendingSanction draft = plugin.sanctions().getDraft(staff);
        if (draft == null || !SanctionFlow.steps(draft).contains(stage)) return;
        var existing = staff.getOpenInventory().getTopInventory().getHolder();
        if (existing instanceof SanctionGUIHolder h && h.staff == staff && h.draft == draft) {
            h.moveTo(stage); render(plugin, h); return;
        }
        var h = new SanctionGUIHolder(stage, staff);
        h.draft = draft;
        h.inventory = Bukkit.createInventory(h, 54,
                plugin.lang().component(staff, "sanction-wizard.title", "player", draft.targetName()));
        render(plugin, h);
        staff.openInventory(h.inventory);
    }

    static void render(FStaffCore p, SanctionGUIHolder h) {
        Inventory next = Bukkit.createInventory(h, 54);
        h.durations.clear();
        h.reasons.clear();
        h.previousSteps.clear();
        h.review = null;
        long now = System.currentTimeMillis();
        List<String> summary = header(p, h, next, now);
        switch (h.stage) {
            case TYPE -> {
                next.setItem(20, button(p, h, Material.FEATHER, "kick", text(p, h, "kick-hint")));
                next.setItem(22, button(p, h, Material.MUSHROOM_STEW, "mute", text(p, h, "mute-hint")));
                next.setItem(24, button(p, h, Material.BOOK, "ban", text(p, h, "ban-hint")));
                next.setItem(31, button(p, h, Material.TNT, "ipban", text(p, h, "ipban-hint")));
            }
            case DURATION -> durations(p, h, next, now);
            case REASON -> reasons(p, h, next);
            case ANNOUNCE -> {
                preview(p, h, next);
                var toggle = button(p, h, h.draft.announce() ? Material.LIME_DYE : Material.GRAY_DYE,
                        h.draft.announce() ? "announce" : "silent",
                        text(p, h, h.draft.announce() ? "announce-hint" : "silent-hint"),
                        text(p, h, "toggle-announce"));
                next.setItem(22, highlight(p, toggle, h.draft.announce()));
                next.setItem(SanctionFlow.CONTINUE, button(p, h, Material.ARROW, "continue"));
            }
            case CONFIRM -> {
                preview(p, h, next);
                h.review = review(p, h);
                summary.add(text(p, h, h.draft.announce() ? "announce" : "silent"));
                if (h.draft.isIpBan()) summary.add(text(p, h, "ipban-hint"));
                if (h.review.needsApproval()) summary.add(extra(p, h, "approval-warning"));
                next.setItem(22, ItemBuilder.of(Material.BOOK, text(p, h, "summary"), summary.toArray(String[]::new)));
                next.setItem(SanctionFlow.SUBMIT, h.review.needsApproval()
                        ? ItemBuilder.of(Material.GOLD_BLOCK, extra(p, h, "second-review"), extra(p, h, "second-hint"))
                        : button(p, h, Material.LIME_CONCRETE, "confirm", text(p, h, "confirm-hint"), extra(p, h, "apply-hint")));
            }
        }
        if (h.stage == Stage.DURATION || h.stage == Stage.REASON) {
            next.setItem(7, ItemBuilder.of(Material.MAP, text(p, h, "page",
                    "page", String.valueOf(h.page + 1), "pages", String.valueOf(h.pages))));
            if (h.page > 0) next.setItem(48, button(p, h, Material.ARROW, "previous"));
            if (h.page + 1 < h.pages) next.setItem(50, button(p, h, Material.ARROW, "next"));
        }
        next.setItem(45, ItemBuilder.of(Material.ARROW, h.stage == Stage.TYPE
                ? extra(p, h, "panel") : text(p, h, "back")));
        next.setItem(53, button(p, h, Material.BARRIER, "cancel"));
        GuiFrame.apply(next);
        for (int slot = 0; slot < 54; slot++)
            if (!Objects.equals(next.getItem(slot), h.inventory.getItem(slot))) h.inventory.setItem(slot, next.getItem(slot));
    }

    static SanctionFlow.Review review(FStaffCore p, SanctionGUIHolder h) {
        boolean approval = h.draft.type() == SanctionType.BAN && h.draft.permanent()
                && p.getConfig().getBoolean("sanctions.double-confirm-permaban", true)
                && !h.staff.hasPermission("fstaffmode.sanciones.bypass-approval");
        return SanctionFlow.Review.of(h.draft, approval);
    }

    private static List<String> header(FStaffCore p, SanctionGUIHolder h, Inventory inv, long now) {
        var steps = SanctionFlow.steps(h.draft);
        int active = steps.indexOf(h.stage);
        var summary = new ArrayList<String>();
        for (int i = 0; i < steps.size(); i++) {
            Stage stage = steps.get(i);
            int slot = SanctionFlow.slot(stage);
            String step = extra(p, h, "steps." + stage.name().toLowerCase(Locale.ROOT));
            if (i < active) h.previousSteps.put(slot, stage);
            String name = extra(p, h, i < active ? "completed" : i == active ? "current" : "upcoming",
                    "number", String.valueOf(i + 1), "step", step);
            String hint = extra(p, h, i < active ? "edit" : i == active ? "active" : "pending");
            Material icon = i < active ? Material.LIME_STAINED_GLASS_PANE :
                    i == active ? Material.CYAN_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE;
            inv.setItem(slot, highlight(p, ItemBuilder.of(icon, name, hint), i == active));
            if (i == active) {
                String oldKey = "step-" + stage.name().toLowerCase(Locale.ROOT);
                summary.add(p.lang().hasCustomText(h.staff, "sanction-wizard." + oldKey)
                        ? text(p, h, oldKey)
                        : extra(p, h, "progress", "current", String.valueOf(i + 1),
                            "total", String.valueOf(steps.size()), "step", step));
            }
        }
        summary.add(text(p, h, "target", "player", h.draft.targetName()));
        if (h.draft.type() != null) summary.add(text(p, h, "type", "type", plainType(p, h)));
        if (h.draft.needsDurationStep() && (h.draft.permanent() || h.draft.durationLabel() != null)) {
            summary.add(text(p, h, "duration", "duration", h.draft.permanent()
                    ? text(p, h, "permanent-value") : h.draft.durationLabel()));
            if (!h.draft.permanent()) {
                summary.add(DurationPreview.expiry(p, h.staff, now, h.draft.durationMillis()));
                summary.add(extra(p, h, "until-applied"));
            }
        }
        var head = ItemBuilder.of(Material.PLAYER_HEAD, text(p, h, "profile", "player", h.draft.targetName()),
                summary.toArray(String[]::new));
        Player online = p.getServer().getPlayer(h.draft.targetUuid());
        if (online != null && h.staff.canSee(online) && head.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(online);
            head.setItemMeta(meta);
        }
        inv.setItem(4, head);
        return summary;
    }

    private static void durations(FStaffCore p, SanctionGUIHolder h, Inventory inv, long now) {
        var durations = p.sanctions().predefinedDurations();
        var page = GuiPage.of(durations.size(), h.page);
        h.page = page.page();
        h.pages = page.pages();
        for (int i = page.start(); i < page.end(); i++) {
            String label = durations.get(i);
            long millis = p.sanctions().parseDurationMillis(label);
            int slot = GuiPage.slot(i - page.start());
            if (DurationPreview.valid(now, millis)) h.durations.put(slot, label);
            inv.setItem(slot, DurationPreview.choice(p, h.staff, label, now, millis,
                    label.equals(h.draft.durationLabel()), text(p, h, "choose-duration")));
        }
        if (durations.isEmpty()) inv.setItem(22, ItemBuilder.of(Material.PAPER, extra(p, h, "no-presets"),
                text(p, h, "duration-hint")));
        inv.setItem(51, button(p, h, Material.ANVIL, "custom-duration", text(p, h, "duration-hint")));
        inv.setItem(49, highlight(p, button(p, h, Material.RED_CONCRETE, "permanent",
                text(p, h, "permanent-hint")), h.draft.permanent()));
    }

    private static void reasons(FStaffCore p, SanctionGUIHolder h, Inventory inv) {
        var reasons = p.sanctions().predefinedReasons();
        var page = GuiPage.of(reasons.size(), h.page);
        h.page = page.page();
        h.pages = page.pages();
        for (int i = page.start(); i < page.end(); i++) {
            var reason = reasons.get(i);
            int slot = GuiPage.slot(i - page.start());
            if (!SanctionFlow.validReason(reason.get("internal"), reason.get("public"))) {
                inv.setItem(slot, ItemBuilder.of(Material.BARRIER, extra(p, h, "invalid-preset")));
                continue;
            }
            h.reasons.put(slot, reason);
            boolean selected = reason.get("internal").equals(h.draft.reasonInternal())
                    && reason.get("public").equals(h.draft.reasonPublic());
            var lore = new ArrayList<String>();
            if (selected) lore.add(extra(p, h, "selected"));
            lore.add(text(p, h, "internal"));
            lore.addAll(ConfigGUI.preview(reason.get("internal")));
            lore.add(text(p, h, "choose-reason"));
            inv.setItem(slot, highlight(p, ItemBuilder.of(Material.PAPER,
                    "<white>" + ItemBuilder.escape(String.valueOf(reason.get("public"))) + "</white>",
                    lore.toArray(String[]::new)), selected));
        }
        if (reasons.isEmpty()) inv.setItem(22, ItemBuilder.of(Material.PAPER, extra(p, h, "no-presets"),
                text(p, h, "custom-reason-hint")));
        inv.setItem(51, button(p, h, Material.WRITABLE_BOOK, "custom-reason", text(p, h, "custom-reason-hint")));
    }

    private static void preview(FStaffCore p, SanctionGUIHolder h, Inventory inv) {
        var internal = new ArrayList<>(ConfigGUI.preview(h.draft.reasonInternal()));
        internal.add(extra(p, h, "silent-result"));
        inv.setItem(20, ItemBuilder.of(Material.WRITABLE_BOOK, text(p, h, "internal"), internal.toArray(String[]::new)));
        String reason = h.draft.reasonPublic();
        var visible = new ArrayList<>(ConfigGUI.preview(reason == null || reason.isBlank() ? "FStaffCore" : reason));
        if (h.draft.type() != SanctionType.MUTE) visible.add(extra(p, h, "recipient"));
        visible.add(extra(p, h, h.draft.announce() ? "public-result" : "no-broadcast"));
        if (h.stage == Stage.ANNOUNCE) visible.add(extra(p, h, "edit-public"));
        inv.setItem(24, ItemBuilder.of(h.draft.announce() ? Material.BELL : Material.PAPER,
                text(p, h, "public"), visible.toArray(String[]::new)));
    }

    private static ItemStack highlight(FStaffCore p, ItemStack item, boolean selected) {
        return selected && p.getConfig().getBoolean("gui.theme.glow-active", true) ? ItemBuilder.glow(item) : item;
    }

    private static String plainType(FStaffCore p, SanctionGUIHolder h) {
        String key = h.draft.isIpBan() ? "ipban" : h.draft.type().name().toLowerCase(Locale.ROOT);
        return PlainTextComponentSerializer.plainText().serialize(p.lang().component(h.staff, "sanction-wizard." + key));
    }
    static String text(FStaffCore p, SanctionGUIHolder h, String key, String... values) {
        return p.lang().text(h.staff, "sanction-wizard." + key, values);
    }
    private static String extra(FStaffCore p, SanctionGUIHolder h, String key, String... values) {
        return p.lang().text(h.staff, "sanction-review." + key, values);
    }
    private static ItemStack button(FStaffCore p, SanctionGUIHolder h, Material m, String key, String... lore) {
        return ItemBuilder.of(m, text(p, h, key), lore);
    }
}
