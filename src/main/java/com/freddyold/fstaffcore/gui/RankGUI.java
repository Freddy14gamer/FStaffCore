package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.ranks.FStaffPermissions;
import com.freddyold.fstaffcore.ranks.RankEditPolicy;
import com.freddyold.fstaffcore.util.GuiFrame;
import com.freddyold.fstaffcore.util.ItemBuilder;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Un solo inventario para rangos, permisos y confirmaciones, con paginas reales. */
public final class RankGUI {
    private RankGUI() { }
    public static void openRankList(FStaffCore p, Player staff) { open(p, staff, null, RankGUIHolder.Stage.LIST); }
    public static void openEdit(FStaffCore p, Player staff, String rank) { open(p, staff, rank, RankGUIHolder.Stage.EDIT); }
    public static void openPermissions(FStaffCore p, Player staff, String rank) { open(p, staff, rank, RankGUIHolder.Stage.PERMISSIONS); }
    public static void openPermissionPicker(FStaffCore p, Player staff, String rank) { openPermissions(p, staff, rank); }
    private static void open(FStaffCore p, Player staff, String rank, RankGUIHolder.Stage stage) {
        if (!StaffAuthorization.canView(staff, "fstaffmode.ranks")) return;
        var h = new RankGUIHolder(stage, staff, rank);
        h.inventory = Bukkit.createInventory(h, 54, p.lang().component(staff, "rank-editor.title"));
        render(p, h); staff.openInventory(h.inventory);
    }

    static void render(FStaffCore p, RankGUIHolder h) {
        Inventory next = Bukkit.createInventory(h, 54); h.entries.clear(); h.permissionValues.clear(); h.categories.clear();
        var provider = p.ranks().provider(h.staff);
        boolean editable = StaffAuthorization.canExecute(h.staff, "fstaffmode.ranks");
        boolean glow = p.getConfig().getBoolean("gui.theme.glow-active", true);
        next.setItem(4, button(p, h, Material.BOOKSHELF, h.rankName == null ? "header" : "rank-name",
                text(p, h, "backend", "backend", provider.providerName()),
                text(p, h, h.busy ? "busy" : h.lastOperationFailed ? "failed" : StaffAuthorization.canExecute(h.staff, "fstaffmode.ranks") ? "can-edit" : "read-only")));
        switch (h.stage) {
            case LIST -> {
                var names = provider.listRankNamesByWeight().stream().filter(n -> n.toLowerCase(Locale.ROOT).contains(h.search.toLowerCase(Locale.ROOT))).toList();
                GuiPage page = page(h, names.size());
                for (int i = page.start(); i < page.end(); i++) {
                    String name = names.get(i); int slot = GuiPage.slot(i - page.start()); h.entries.put(slot, name);
                    next.setItem(slot, ItemBuilder.of(Material.NAME_TAG, "<white><bold>" + ItemBuilder.escape(name) + "</bold></white>",
                            text(p, h, "weight-value", "weight", String.valueOf(provider.getRankWeight(name))),
                            text(p, h, "permission-count", "count", String.valueOf(provider.getRankPermissions(name).size())), text(p, h, "edit-hint")));
                }
                if (names.isEmpty()) next.setItem(22, empty(p, h));
                if (editable) next.setItem(46, button(p, h, Material.EMERALD, "create"));
                if (editable) next.setItem(51, button(p, h, Material.PAPER, "individual", text(p, h, "individual-hint")));
                navigation(p, h, next, names.size());
            }
            case EDIT -> {
                h.expectedPrefix = provider.getRankPrefix(h.rankName); h.expectedWeight = provider.getRankWeight(h.rankName);
                var assigned = provider.getRankPermissions(h.rankName);
                if (h.newlyCreated && editable) next.setItem(13, button(p, h, Material.PAPER, "created-guide", text(p, h, "created-guide-hint")));
                else next.setItem(13, ItemBuilder.of(Material.SHIELD, text(p, h, "summary"),
                        text(p, h, "permission-count", "count", String.valueOf(assigned.size())),
                        sensitiveCount(p, h, assigned), text(p, h, "direct-only")));
                next.setItem(20, button(p, h, Material.NAME_TAG, "prefix", text(p, h, "prefix-value", "prefix", AdminMenu.compact(h.expectedPrefix, 52)),
                        text(p, h, editable ? "prefix-hint" : "read-only")));
                next.setItem(22, button(p, h, Material.EXPERIENCE_BOTTLE, "weight", text(p, h, "weight-value", "weight", String.valueOf(h.expectedWeight)), text(p, h, editable ? "weight-hint" : "read-only")));
                if (editable) next.setItem(21, button(p, h, Material.ARROW, "decrease", text(p, h, "weight-step")));
                if (editable) next.setItem(23, button(p, h, Material.ARROW, "increase", text(p, h, "weight-step")));
                next.setItem(24, button(p, h, Material.BOOK, "permissions", text(p, h, "permission-count", "count", String.valueOf(assigned.size())), sensitiveCount(p, h, assigned)));
                if (editable) next.setItem(30, button(p, h, Material.PLAYER_HEAD, "assign", text(p, h, "assign-hint")));
                if (editable) next.setItem(31, button(p, h, Material.EMERALD, "assign-self", text(p, h, "assign-self-hint")));
                if (editable) next.setItem(32, button(p, h, Material.REDSTONE_BLOCK, "delete", text(p, h, "delete-hint")));
            }
            case PERMISSIONS, PERMISSION_PICKER -> {
                var assigned = provider.getRankPermissions(h.rankName);
                List<String> entries = AdminMenu.permissions(FStaffPermissions.all(p), assigned, h.filter, h.search, h.sensitiveOnly);
                GuiPage page = page(h, entries.size());
                for (int i = page.start(); i < page.end(); i++) {
                    String node = entries.get(i); boolean active = assigned.contains(node); int slot = GuiPage.slot(i - page.start());
                    h.entries.put(slot, node); h.permissionValues.put(slot, active);
                    var lore = new ArrayList<String>(); lore.add(text(p, h, "node", "node", node));
                    lore.add(text(p, h, active ? "on" : "off")); lore.add(text(p, h, "direct-only"));
                    if (RankEditPolicy.sensitive(node)) lore.add(text(p, h, "sensitive"));
                    lore.add(text(p, h, editable ? "toggle-hint" : "read-only"));
                    ItemStack item = ItemBuilder.of(active ? Material.LIME_DYE : Material.GRAY_DYE,
                            "<white>" + ItemBuilder.escape(node.startsWith("fstaffmode.") ? node.substring(11) : node) + "</white>", lore.toArray(String[]::new));
                    next.setItem(slot, active && glow ? ItemBuilder.glow(item) : item);
                }
                next.setItem(8, button(p, h, Material.HOPPER, "filter", text(p, h, "categories." + h.filter.name().toLowerCase(Locale.ROOT))));
                if (entries.isEmpty()) next.setItem(22, empty(p, h));
                var shield = ItemBuilder.of(Material.SHIELD,
                        AdminMenu.text(p, h.staff, h.sensitiveOnly ? "sensitive-active" : "sensitive-toggle"),
                        sensitiveCount(p, h, assigned), AdminMenu.text(p, h.staff, "sensitive-hint"));
                next.setItem(47, h.sensitiveOnly && glow ? ItemBuilder.glow(shield) : shield);
                if (editable) next.setItem(51, button(p, h, Material.WRITABLE_BOOK, "custom", text(p, h, "custom-hint")));
                navigation(p, h, next, entries.size());
            }
            case FILTER -> {
                var categories = RankEditPolicy.Category.values();
                var known = FStaffPermissions.all(p);
                var assigned = provider.getRankPermissions(h.rankName);
                for (int i = 0; i < categories.length; i++) {
                    int slot = GuiPage.slot(i); var category = categories[i]; h.categories.put(slot, category);
                    Material icon = switch (category) {
                        case ALL -> Material.BOOKSHELF;
                        case STAFF -> Material.COMPASS;
                        case SANCTIONS -> Material.ANVIL;
                        case INVESTIGATION -> Material.SPYGLASS;
                        case MANAGEMENT -> Material.COMPARATOR;
                        case OTHER -> Material.CHEST;
                        case ASSIGNED -> Material.LIME_DYE;
                    };
                    int count = AdminMenu.permissions(known, assigned, category, h.search, h.sensitiveOnly).size();
                    ItemStack item = button(p, h, icon, "categories." + category.name().toLowerCase(Locale.ROOT),
                            AdminMenu.text(p, h.staff, "results", "count", String.valueOf(count)),
                            category == h.filter ? p.lang().text(h.staff, "config-editor.selected") : text(p, h, "filter-hint"));
                    next.setItem(slot, category == h.filter && glow ? ItemBuilder.glow(item) : item);
                }
            }
            case CONFIRM -> {
                var lore = new ArrayList<String>();
                lore.add(text(p, h, "action-" + h.action.name().toLowerCase(Locale.ROOT)));
                if (h.rankName != null) lore.add(text(p, h, "rank-name"));
                if (h.node != null) lore.add(text(p, h, "node", "node", h.node));
                if (h.action == RankGUIHolder.Action.PERMISSION) lore.add(text(p, h, h.expectedAssigned ? "turn-off" : "turn-on"));
                if (h.targetName != null) {
                    lore.add(text(p, h, "target", "player", h.targetName));
                    lore.add(text(p, h, "duration", "duration", h.duration == null ? text(p, h, "permanent") : AdminMenu.duration(h.duration)));
                    if (h.action == RankGUIHolder.Action.ASSIGN_RANK) {
                        lore.add(text(p, h, provider.providerName().equals("LuckPerms") ? "assignment-adds-group" : "assignment-replaces-rank"));
                        if (h.staff.getUniqueId().equals(h.targetUuid)) lore.add(text(p, h, "assign-self-warning"));
                    }
                }
                if (h.action == RankGUIHolder.Action.DELETE) {
                    lore.add(text(p, h, "weight-value", "weight", String.valueOf(h.expectedWeight)));
                    lore.add(text(p, h, "permission-count", "count", String.valueOf(h.expectedPermissions.size())));
                    lore.add(text(p, h, "delete-warning"));
                }
                next.setItem(22, ItemBuilder.of(Material.PAPER, text(p, h, "summary"), lore.toArray(String[]::new)));
                if (editable && !h.busy) next.setItem(40, button(p, h,
                        h.action == RankGUIHolder.Action.DELETE ? Material.RED_CONCRETE : Material.LIME_CONCRETE,
                        "confirm", AdminMenu.text(p, h.staff, "left-confirm")));
            }
        }
        next.setItem(45, button(p, h, Material.ARROW, "back")); next.setItem(53, button(p, h, Material.BARRIER, "close"));
        if (h.busy) next.setItem(49, button(p, h, Material.CLOCK, "busy"));
        else if (h.lastOperationFailed) next.setItem(49, button(p, h, Material.RED_DYE, "failed"));
        GuiFrame.apply(next);
        for (int slot = 0; slot < 54; slot++) if (!java.util.Objects.equals(next.getItem(slot), h.inventory.getItem(slot))) h.inventory.setItem(slot, next.getItem(slot));
    }

    private static GuiPage page(RankGUIHolder h, int count) { GuiPage page = GuiPage.of(count, h.page); h.page = page.page(); h.pages = page.pages(); return page; }
    private static String sensitiveCount(FStaffCore p, RankGUIHolder h, List<String> assigned) {
        long count = assigned.stream().filter(RankEditPolicy::sensitive).count();
        return AdminMenu.text(p, h.staff, "sensitive-count", "count", String.valueOf(count));
    }

    private static ItemStack empty(FStaffCore p, RankGUIHolder h) {
        return ItemBuilder.of(Material.GRAY_DYE, AdminMenu.text(p, h.staff, "no-results"),
                AdminMenu.text(p, h.staff, "clear-filters"));
    }

    private static void navigation(FStaffCore p, RankGUIHolder h, Inventory inv, int total) {
        if (h.page > 0) inv.setItem(48, button(p, h, Material.ARROW, "previous"));
        if (h.page + 1 < h.pages) inv.setItem(50, button(p, h, Material.ARROW, "next"));
        inv.setItem(49, ItemBuilder.of(Material.PAPER, p.lang().text(h.staff, "config-editor.page", "page", String.valueOf(h.page + 1), "pages", String.valueOf(h.pages)),
                AdminMenu.text(p, h.staff, "results", "count", String.valueOf(total)), text(p, h, "refresh")));
        inv.setItem(52, button(p, h, Material.SPYGLASS, "search", text(p, h, "search-value", "query", h.search.isBlank() ? "-" : AdminMenu.compact(h.search, 42)),
                AdminMenu.text(p, h.staff, "clear-filters")));
    }
    static String text(FStaffCore p, RankGUIHolder h, String key, String... values) {
        var args = new ArrayList<String>(List.of(values)); args.add("rank"); args.add(h.rankName == null ? "-" : h.rankName);
        return p.lang().text(h.staff, "rank-editor." + key, args.toArray(String[]::new));
    }
    private static ItemStack button(FStaffCore p, RankGUIHolder h, Material material, String key, String... lore) { return ItemBuilder.of(material, text(p, h, key), lore); }
    public static boolean isPermissionBackSlot(int slot) { return slot == 45; }
    public static boolean isPermissionCustomSlot(int slot) { return slot == 51; }
    public static int permissionIndexForSlot(int slot) { return GuiPage.index(slot); }
}
