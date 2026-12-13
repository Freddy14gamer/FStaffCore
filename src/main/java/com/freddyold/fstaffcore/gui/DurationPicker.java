package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.GuiFrame;
import com.freddyold.fstaffcore.util.ItemBuilder;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Las duraciones de rangos usan la misma lista y cuadrícula que las sanciones. */
public final class DurationPicker {
    private DurationPicker() { }
    public static void open(FStaffCore plugin, Player viewer, String titleMiniMessage, Consumer<Long> onPick) {
        open(plugin, viewer, titleMiniMessage, onPick, null);
    }
    public static void open(FStaffCore plugin, Player viewer, String titleMiniMessage, Consumer<Long> onPick, Runnable onCancel) {
        if (!StaffAuthorization.canExecute(viewer, "fstaffmode.ranks")) return;
        var holder = new DurationPickerHolder(viewer, onPick, onCancel);
        holder.durations = List.copyOf(plugin.sanctions().predefinedDurations());
        var title = titleMiniMessage == null || titleMiniMessage.isBlank()
                ? plugin.lang().component(viewer, "duration-menu.title")
                : MiniMessage.miniMessage().deserialize(titleMiniMessage);
        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.setInventory(inv);
        render(plugin, holder);
        viewer.openInventory(inv);
    }

    static void render(FStaffCore p, DurationPickerHolder h) {
        Inventory next = Bukkit.createInventory(h, 54);
        h.entries.clear();
        Player viewer = h.viewer();
        GuiPage page = GuiPage.of(h.durations.size(), h.page);
        h.page = page.page();
        h.pages = page.pages();
        long now = System.currentTimeMillis();
        for (int i = page.start(); i < page.end(); i++) {
            String label = h.durations.get(i);
            int slot = GuiPage.slot(i - page.start());
            long millis = p.sanctions().parseDurationMillis(label);
            if (DurationPreview.valid(now, millis)) h.entries.put(slot, label);
            next.setItem(slot, DurationPreview.choice(p, viewer, label, now, millis, false,
                    p.lang().text(viewer, "sanction-review.choose-rank-duration")));
        }
        if (h.durations.isEmpty()) next.setItem(22, ItemBuilder.of(Material.PAPER,
                p.lang().text(viewer, "sanction-review.no-presets"),
                p.lang().text(viewer, "sanction-wizard.duration-hint")));
        next.setItem(4, ItemBuilder.of(Material.CLOCK, p.lang().text(viewer, "duration-menu.header"),
                p.lang().text(viewer, "sanction-review.until-applied")));
        next.setItem(7, ItemBuilder.of(Material.MAP, p.lang().text(viewer, "sanction-wizard.page",
                "page", String.valueOf(h.page + 1), "pages", String.valueOf(h.pages))));
        next.setItem(49, ItemBuilder.of(Material.RED_CONCRETE, p.lang().text(viewer, "sanction-wizard.permanent"),
                p.lang().text(viewer, "sanction-review.no-expiry"),
                p.lang().text(viewer, "sanction-review.choose-rank-duration")));
        next.setItem(51, ItemBuilder.of(Material.ANVIL, p.lang().text(viewer, "sanction-wizard.custom-duration"),
                p.lang().text(viewer, "sanction-wizard.duration-hint")));
        next.setItem(53, ItemBuilder.of(Material.BARRIER, p.lang().text(viewer, "dashboard.close")));
        if (h.onCancel != null) next.setItem(45, ItemBuilder.of(Material.ARROW, p.lang().text(viewer, "config-editor.back")));
        if (h.page > 0) next.setItem(48, ItemBuilder.of(Material.ARROW, p.lang().text(viewer, "sanction-wizard.previous")));
        if (h.page + 1 < h.pages) next.setItem(50, ItemBuilder.of(Material.ARROW, p.lang().text(viewer, "sanction-wizard.next")));
        GuiFrame.apply(next);
        for (int slot = 0; slot < 54; slot++) if (!Objects.equals(next.getItem(slot), h.getInventory().getItem(slot)))
            h.getInventory().setItem(slot, next.getItem(slot));
    }
}
