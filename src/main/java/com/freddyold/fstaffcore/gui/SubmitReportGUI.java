package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.GuiFrame;
import com.freddyold.fstaffcore.util.ItemBuilder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** El formulario público no consulta permisos del objetivo ni expone datos de moderación. */
public final class SubmitReportGUI implements FStaffGuiHolder {
    enum Category {
        CHEATS(11, "cheats", Material.ENDER_PEARL),
        CHAT(13, "chat", Material.OAK_SIGN),
        SPAM(15, "spam", Material.PAPER),
        GRIEF(29, "grief", Material.CRACKED_STONE_BRICKS),
        SCAM(31, "scam", Material.EMERALD),
        EXPLOIT(33, "exploit", Material.REDSTONE);
        final int slot;
        final String key;
        final Material icon;
        Category(int slot, String key, Material icon) {
            this.slot = slot;
            this.key = key;
            this.icon = icon;
        }
    }

    static final int SEND = 42, CUSTOM = 40, BACK = 45, CLOSE = 53;
    private final FStaffCore plugin;
    final Player viewer;
    final Player target;
    private final Inventory inventory;
    final Map<Integer,String> choices = new HashMap<>();
    String reason;
    boolean busy;
    long lastClick;

    private SubmitReportGUI(FStaffCore plugin, Player viewer, Player target) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.target = target;
        this.inventory = Bukkit.createInventory(this, 54,
                plugin.lang().component(viewer, "submit-report.title", "player", target.getName()));
    }

    public static void select(FStaffCore plugin, Player viewer) {
        GenericPlayerSelector.openPublic(viewer, plugin.lang().text(viewer, "submit-report.choose"),
                target -> open(plugin, viewer, target));
    }

    public static void open(FStaffCore plugin, Player viewer, Player target) {
        if (!plugin.reports().available(viewer, target) || !plugin.reports().ready(viewer)) return;
        var menu = new SubmitReportGUI(plugin, viewer, target);
        menu.render();
        viewer.openInventory(menu.inventory);
    }

    private String text(String key, String... values) {
        return plugin.lang().text(viewer, "submit-report." + key, values);
    }

    void render() {
        Inventory next = Bukkit.createInventory(this, 54);
        choices.clear();
        boolean reviewing = reason != null;
        var head = ItemBuilder.of(Material.PLAYER_HEAD, text("target", "player", target.getName()),
                text(reviewing ? "review" : "pick"), text("private"));
        if (head.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(target);
            head.setItemMeta(meta);
        }
        next.setItem(4, head);
        if (reviewing) {
            next.setItem(22, ItemBuilder.of(Material.BOOK, text("reason"), HistoryPresentation.wrap(reason, 42)
                    .stream().map(ItemBuilder::escape).toArray(String[]::new)));
            next.setItem(SEND, ItemBuilder.of(Material.LIME_CONCRETE, text("send"),
                    text("target", "player", target.getName()), text("private")));
        } else {
            for (var cat : Category.values()) {
                var component = plugin.lang().component(viewer, "submit-report.categories." + cat.key);
                String value = PlainTextComponentSerializer.plainText().serialize(component);
                choices.put(cat.slot, value);
                next.setItem(cat.slot, ItemBuilder.of(cat.icon, "<white>" + ItemBuilder.escape(value) + "</white>", text("hint")));
            }
            next.setItem(CUSTOM, ItemBuilder.of(Material.WRITABLE_BOOK, text("custom"), text("custom-hint")));
        }
        next.setItem(BACK, ItemBuilder.of(Material.ARROW, text(reviewing ? "edit" : "back")));
        next.setItem(CLOSE, ItemBuilder.of(Material.BARRIER, text("cancel")));
        GuiFrame.apply(next);
        for (int slot = 0; slot < 54; slot++) {
            if (!Objects.equals(inventory.getItem(slot), next.getItem(slot))) inventory.setItem(slot, next.getItem(slot));
        }
    }

    @Override public @NotNull Inventory getInventory() { return inventory; }
}
