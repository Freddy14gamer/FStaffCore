package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.util.GuiFrame;
import com.freddyold.fstaffcore.util.ItemBuilder;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import com.freddyold.fstaffcore.FStaffCore;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/** El selector público nunca ofrece datos de moderación ni filtra por mundo. */
public final class GenericPlayerSelector {
    private GenericPlayerSelector() { }

    public static void open(Player viewer, String titleMiniMessage, Consumer<Player> onSelect) {
        open(viewer, titleMiniMessage, onSelect, null);
    }

    public static void open(Player viewer, String titleMiniMessage, Consumer<Player> onSelect, Runnable onCancel) {
        show(new GenericPlayerSelectorHolder(viewer, onSelect, onCancel, List.of(), titleMiniMessage, 0));
    }

    public static void openPublic(Player viewer, String titleMiniMessage, Consumer<Player> onSelect) {
        openPublic(viewer, titleMiniMessage, onSelect, null);
    }

    public static void openPublic(Player viewer, String titleMiniMessage, Consumer<Player> onSelect, Runnable onCancel) {
        show(new GenericPlayerSelectorHolder(viewer, onSelect, onCancel, List.of(), titleMiniMessage, 0, true));
    }

    static void show(GenericPlayerSelectorHolder h) {
        if (!allowed(h)) return;
        var inventory = Bukkit.createInventory(h, 54, MiniMessage.miniMessage().deserialize(h.titleMiniMessage()));
        h.setInventory(inventory);
        h.submitted = false;
        render(h);
        h.viewer().openInventory(inventory);
    }

    static boolean allowed(GenericPlayerSelectorHolder h) {
        return StaffAuthorization.sameSession(h.viewer()) && (h.publicView || h.viewer().hasPermission("fstaffmode.use"));
    }

    static boolean visible(Player viewer, Player target) {
        return StaffAuthorization.sameSession(viewer) && StaffAuthorization.sameSession(target)
                && viewer != target && viewer.canSee(target);
    }

    public static boolean publicCandidate(Player viewer, Player target) {
        if (!visible(viewer, target)) return false;
        var plugin = FStaffCore.getInstance();
        return plugin != null && plugin.vanish() != null && !plugin.vanish().isVanished(target);
    }

    static boolean eligible(GenericPlayerSelectorHolder h, Player target) {
        if (!allowed(h) || !matches(target.getName(), h.search)) return false;
        if (h.publicView) return publicCandidate(h.viewer(), target);
        return visible(h.viewer(), target) && (!h.sameWorld || h.viewer().getWorld() == target.getWorld());
    }

    static boolean matches(String name, String search) {
        return name.toLowerCase(Locale.ROOT).contains(search.strip().toLowerCase(Locale.ROOT));
    }

    static Comparator<Player> order(boolean descending) {
        Comparator<Player> byName = Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Player::getUniqueId);
        return descending ? byName.reversed() : byName;
    }

    static String text(GenericPlayerSelectorHolder h, String key, String... values) {
        return FStaffCore.getInstance().lang().text(h.viewer(), "player-picker." + key, values);
    }

    static void render(GenericPlayerSelectorHolder h) {
        if (!allowed(h)) return;
        Inventory next = Bukkit.createInventory(h, 54);
        h.setCandidates(Bukkit.getOnlinePlayers().stream().filter(p -> eligible(h, p))
                .sorted(order(h.descending)).map(Player.class::cast).toList());
        GuiPage page = GuiPage.of(h.candidates().size(), h.page);
        h.page = page.page();
        for (int i = page.start(); i < page.end(); i++) {
            Player candidate = h.candidates().get(i);
            next.setItem(GuiPage.slot(i - page.start()), skull(h, candidate));
        }
        var plugin = FStaffCore.getInstance();
        var search = ItemBuilder.of(Material.SPYGLASS, text(h, "search"),
                h.search.isEmpty() ? text(h, "all-names") : text(h, "query", "name", h.search),
                text(h, "search-hint"), text(h, "clear-hint"));
        next.setItem(2, highlight(search, !h.search.isEmpty()));
        next.setItem(4, ItemBuilder.of(Material.COMPASS, text(h, "results", "count", Integer.toString(h.candidates().size())),
                text(h, "order", "order", h.descending ? "Z → A" : "A → Z"), text(h, "sort-hint")));
        if (!h.publicView) next.setItem(6, highlight(ItemBuilder.of(Material.GRASS_BLOCK,
                text(h, h.sameWorld ? "local-world" : "all-worlds"), text(h, "world-hint")), h.sameWorld));
        if (h.onCancel() != null) next.setItem(45, ItemBuilder.of(Material.ARROW, plugin.lang().text(h.viewer(), "config-editor.back")));
        next.setItem(49, ItemBuilder.of(Material.CLOCK, plugin.lang().text(h.viewer(), "config-editor.page",
                "page", String.valueOf(page.page() + 1), "pages", String.valueOf(page.pages())), text(h, "refresh")));
        if (page.page() > 0) next.setItem(48, ItemBuilder.of(Material.ARROW, plugin.lang().text(h.viewer(), "config-editor.previous")));
        if (page.page() + 1 < page.pages()) next.setItem(50, ItemBuilder.of(Material.ARROW, plugin.lang().text(h.viewer(), "config-editor.next")));
        next.setItem(53, ItemBuilder.of(Material.BARRIER, plugin.lang().text(h.viewer(), "dashboard.close")));
        if (h.candidates().isEmpty()) next.setItem(22, ItemBuilder.of(Material.PAPER, text(h, "empty"), text(h, "reset")));
        GuiFrame.apply(next);
        for (int slot = 0; slot < 54; slot++) {
            var old = h.getInventory().getItem(slot);
            var replacement = next.getItem(slot);
            if (Objects.equals(old, replacement)) continue;
            if (old != null && replacement != null && GuiFrame.isDecoration(old) && GuiFrame.isDecoration(replacement)) continue;
            h.getInventory().setItem(slot, replacement);
        }
    }

    private static ItemStack highlight(ItemStack item, boolean active) {
        return active && FStaffCore.getInstance().getConfig().getBoolean("gui.theme.glow-active", true)
                ? ItemBuilder.glow(item) : item;
    }

    private static NamespacedKey ownerKey() {
        return new NamespacedKey(FStaffCore.getInstance(), "selector-owner");
    }

    static boolean represents(ItemStack item, Player candidate) {
        if (item == null || item.getType() != Material.PLAYER_HEAD || !(item.getItemMeta() instanceof SkullMeta meta)) return false;
        var owner = meta.getOwningPlayer();
        return owner != null && candidate.getUniqueId().equals(owner.getUniqueId())
                && candidate.getUniqueId().toString().equals(meta.getPersistentDataContainer().get(ownerKey(), PersistentDataType.STRING));
    }

    private static ItemStack skull(GenericPlayerSelectorHolder h, Player target) {
        String name = text(h, "name", "name", target.getName());
        ItemStack item = h.publicView ? ItemBuilder.of(Material.PLAYER_HEAD, name, text(h, "choose"))
                : ItemBuilder.of(Material.PLAYER_HEAD, name,
                        text(h, "world", "world", target.getWorld().getName()),
                        text(h, "latency", "ping", Integer.toString(target.getPing())), text(h, "choose"));
        if (item.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(target);
            meta.getPersistentDataContainer().set(ownerKey(), PersistentDataType.STRING, target.getUniqueId().toString());
            item.setItemMeta(meta);
        }
        return item;
    }
}
