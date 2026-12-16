package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.HistoryEntry;
import com.freddyold.fstaffcore.storage.HistoryRepository;
import com.freddyold.fstaffcore.util.GuiFrame;
import com.freddyold.fstaffcore.util.ItemBuilder;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

/** El mismo inventario sirve para ver, filtrar y gestionar las sanciones. */
public final class UnifiedHistoryGUI {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    static final int SUMMARY=0, ACTIVE=7, REPORTS=9, JUMP=44, PERIOD=46, SORT=52;
    private UnifiedHistoryGUI() { }

    public static void open(FStaffCore plugin, Player staff, OfflinePlayer target) {
        open(plugin, staff, target, null);
    }

    public static void open(FStaffCore plugin, Player staff, OfflinePlayer target, Runnable returnToReports) {
        open(plugin, staff, target, null, 0, returnToReports);
    }

    static void openReadOnly(FStaffCore plugin, Player staff, OfflinePlayer target, HistoryEntry.Kind category, int page) {
        open(plugin, staff, target, category, page, null);
    }

    private static void open(FStaffCore plugin, Player staff, OfflinePlayer target, HistoryEntry.Kind category,
                             int page, Runnable returnToReports) {
        if (!StaffAuthorization.canView(staff, "fstaffmode.logs")) {
            plugin.lang().send(staff, "general.no-permission"); return;
        }
        UnifiedHistoryHolder holder = new UnifiedHistoryHolder(staff, target, category != null, returnToReports);
        holder.category = category;
        holder.page = Math.max(0, page);
        holder.inventory = Bukkit.createInventory(holder, 54, plugin.lang().component(staff, "history.title", "player", name(target)));
        holder.inventory.setItem(22, item(plugin, holder, Material.CLOCK, "loading"));
        GuiFrame.apply(holder.inventory, material(plugin, "frame-material", Material.GRAY_STAINED_GLASS_PANE));
        staff.openInventory(holder.inventory);
        if (!visible(holder)) return;
        snapshot(plugin, holder);
        load(plugin, holder, () -> { });
        resume(plugin, holder);
    }

    static void snapshot(FStaffCore plugin, UnifiedHistoryHolder holder) {
        plugin.storage().queryLatestSnapshot(holder.target.getUniqueId().toString(), snapshot -> {
            if (!visible(holder) || !StaffAuthorization.canView(holder.viewer, "fstaffmode.logs")) return;
            holder.snapshot = snapshot;
            if (!holder.failed) holder.inventory.setItem(4, skull(plugin, holder));
        });
    }

    static void resume(FStaffCore plugin, UnifiedHistoryHolder holder) {
        Player staff = holder.viewer;
        HistoryAutoRefresh.start(plugin, staff, UnifiedHistoryHolder.class, done -> {
            if (!visible(holder) || holder.busy) { done.run(); return; }
            if (!StaffAuthorization.canView(staff, "fstaffmode.logs")) {
                staff.closeInventory(); done.run(); return;
            }
            if (holder.stage != UnifiedHistoryHolder.Stage.LIST || holder.failed) {
                if (!holder.failed && holder.selected != null
                        && (holder.stage == UnifiedHistoryHolder.Stage.DETAIL || holder.stage == UnifiedHistoryHolder.Stage.CONFIRM)
                        && (holder.actionsVisible || holder.selected.expiresAt() > 0)) details(plugin, holder);
                done.run(); return;
            }
            load(plugin, holder, done);
        });
    }

    static boolean visible(UnifiedHistoryHolder holder) {
        return holder.viewer.isOnline() && holder.viewer.getOpenInventory().getTopInventory() == holder.inventory;
    }

    static void load(FStaffCore plugin, UnifiedHistoryHolder holder, Runnable done) {
        if (holder.busy || !visible(holder)) { done.run(); return; }
        holder.busy = true;
        int revision = holder.revision;
        plugin.storage().queryHistoryPage(holder.target.getUniqueId().toString(), holder.category, holder.reason,
                holder.page, holder.reasonPage, holder.stage == UnifiedHistoryHolder.Stage.FILTER,
                holder.queryFilter(System.currentTimeMillis()), page -> {
                    holder.busy = false;
                    try {
                        if (!visible(holder) || revision != holder.revision) return;
                        if (!StaffAuthorization.canView(holder.viewer, "fstaffmode.logs")) {
                            holder.viewer.closeInventory(); return;
                        }
                        if (page == null) { failed(plugin, holder); return; }
                        holder.failed = false;
                        int requestedIndex = holder.pendingIndex;
                        holder.pendingIndex = -1;
                        holder.page = page.page(); holder.pages = page.pages();
                        holder.total = page.total();
                        // En LIST la consulta económica no trae motivos. Conserva el cursor anterior.
                        if (holder.stage == UnifiedHistoryHolder.Stage.FILTER) {
                            holder.reasonPage = page.reasonPage(); holder.reasonPages = page.reasonPages();
                        }
                        if (requestedIndex >= 0 && HistoryNavigation.pageOf(requestedIndex) == page.page()
                                && requestedIndex % HistoryRepository.PAGE_SIZE < page.entries().size()) {
                            holder.entries.clear();
                            for (int i = 0; i < page.entries().size(); i++)
                                holder.entries.put(GuiPage.slot(i), page.entries().get(i));
                            holder.select(requestedIndex);
                            details(plugin, holder);
                            return;
                        }
                        render(plugin, holder, page);
                    } finally { done.run(); }
                });
    }

    private static void failed(FStaffCore plugin, UnifiedHistoryHolder holder) {
        // Nunca permitir botones de una página anterior cuando falla una consulta de filtros.
        holder.failed = true;
        holder.pendingIndex = -1;
        holder.entries.clear();
        holder.reasons.clear();
        Inventory prepared = Bukkit.createInventory(holder, 54);
        prepared.setItem(22, ItemBuilder.of(Material.REDSTONE_TORCH, label(plugin, holder, "load-error"),
                label(plugin, holder, "retry")));
        prepared.setItem(49, ItemBuilder.of(Material.CLOCK, label(plugin, holder, "retry")));
        prepared.setItem(53, item(plugin, holder, Material.BARRIER, "close"));
        update(plugin, holder, prepared);
    }

    private static String label(FStaffCore plugin, UnifiedHistoryHolder holder, String key, String... values) {
        return plugin.lang().text(holder.viewer, "history-review." + key, values);
    }

    private static String reasonPreview(FStaffCore plugin, UnifiedHistoryHolder holder, String reason) {
        return HistoryPresentation.preview(reason, plugin.getConfig().getInt("gui.history.lore-line-width", 48));
    }

    private static void render(FStaffCore plugin, UnifiedHistoryHolder holder, HistoryRepository.Page page) {
        Inventory prepared = Bukkit.createInventory(holder, 54);
        prepared.setItem(4, skull(plugin, holder));
        prepared.setItem(8, selected(plugin, item(plugin, holder, material(plugin, "filter-material", Material.HOPPER), "filter",
                text(plugin, holder, "filter-category", "category", plain(plugin, holder, holder.category == null ? "all" : categoryKey(holder.category))),
                text(plugin, holder, "filter-reason", "reason", holder.reason == null ? plain(plugin, holder, "all-reasons") : reasonPreview(plugin, holder, holder.reason)),
                text(plugin, holder, holder.stage == UnifiedHistoryHolder.Stage.FILTER ? "view-results" : "filter-hint"),
                label(plugin, holder, holder.filtered() ? "clear" : "no-filter")), holder.filtered()));
        holder.entries.clear(); holder.reasons.clear();
        if (holder.stage == UnifiedHistoryHolder.Stage.FILTER) {
            prepared.setItem(10, category(plugin, holder, null));
            HistoryEntry.Kind[] categories = HistoryEntry.Kind.values();
            for (int i = 0; i < categories.length; i++) prepared.setItem(11 + i,
                    category(plugin, holder, categories[i]));
            prepared.setItem(16, selected(plugin, item(plugin, holder, Material.MILK_BUCKET, "clear-reason",
                    text(plugin, holder, holder.reason == null ? "selected" : "select")), holder.reason == null));
            prepared.setItem(15, item(plugin, holder, Material.LIME_DYE, "view-results",
                    text(plugin, holder, "head-count", "count", Integer.toString(holder.total))));
            if (page.reasons().isEmpty()) prepared.setItem(31,
                    ItemBuilder.of(Material.PAPER, label(plugin, holder, "empty-reasons")));
            for (int i = 0; i < page.reasons().size(); i++) {
                int slot = GuiPage.slot(i + 7); String reason = page.reasons().get(i); holder.reasons.put(slot, reason);
                var reasonLore = new ArrayList<String>();
                wrapped(plugin, holder, reasonLore, "reason-line", "reason-line", reason);
                reasonLore.add(text(plugin, holder, reason.equals(holder.reason) ? "selected" : "reason-hint"));
                prepared.setItem(slot, selected(plugin, ItemBuilder.of(Material.PAPER,
                        text(plugin, holder, "reason-option", "reason", reasonPreview(plugin, holder, reason)),
                        reasonLore.toArray(String[]::new)), reason.equals(holder.reason)));
            }
            navigation(plugin, holder, prepared, holder.reasonPage, holder.reasonPages);
        } else {
            var kinds = HistoryEntry.Kind.values();
            for (int i = 0; i < HistoryNavigation.TABS.size(); i++) {
                prepared.setItem(HistoryNavigation.TABS.get(i), category(plugin, holder, i == 0 ? null : kinds[i-1]));
            }
            for (int i = 0; i < page.entries().size(); i++) {
                HistoryEntry entry = page.entries().get(i); int slot = GuiPage.slot(i);
                holder.entries.put(slot, entry); prepared.setItem(slot, entryItem(plugin, holder, entry));
            }
            if (page.entries().isEmpty()) prepared.setItem(22, item(plugin, holder, Material.PAPER, "empty"));
            navigation(plugin, holder, prepared, holder.page, holder.pages);
        }
        reviewControls(plugin, holder, prepared, page.periodCounts());
        if (holder.stage == UnifiedHistoryHolder.Stage.FILTER || holder.readOnly)
            prepared.setItem(45, item(plugin, holder, Material.ARROW, "back"));
        else if (holder.returnToReports != null)
            prepared.setItem(45, ItemBuilder.of(Material.ARROW, label(plugin, holder, "reports")));
        else if (StaffAuthorization.canView(holder.viewer, "fstaffmode.use"))
            prepared.setItem(45, item(plugin, holder, Material.ARROW, "panel"));
        prepared.setItem(53, item(plugin, holder, Material.BARRIER, "close"));
        update(plugin, holder, prepared);
    }

    private static void reviewControls(FStaffCore plugin, UnifiedHistoryHolder holder, Inventory inventory,
                                       HistoryRepository.Counts counts) {
        String period = label(plugin, holder, holder.period.key);
        inventory.setItem(PERIOD, selected(plugin, ItemBuilder.of(Material.CLOCK,
                label(plugin, holder, "period"), period, label(plugin, holder, "period-hint")),
                holder.period != UnifiedHistoryHolder.Period.ALL));
        inventory.setItem(ACTIVE, selected(plugin, ItemBuilder.of(Material.LIME_DYE,
                label(plugin, holder, "active-filter"), label(plugin, holder, holder.activeOnly ? "active-only" : "active-all"),
                label(plugin, holder, "active-hint")), holder.activeOnly));
        inventory.setItem(SORT, ItemBuilder.of(Material.COMPARATOR, label(plugin, holder, "sort-order"),
                label(plugin, holder, holder.oldestFirst ? "sort-oldest" : "sort-newest")));
        if (holder.stage == UnifiedHistoryHolder.Stage.LIST) {
            if (StaffAuthorization.canView(holder.viewer,"fstaffmode.use")) {
                inventory.setItem(REPORTS, ItemBuilder.of(Material.BELL, label(plugin, holder, "received-reports"),
                        label(plugin, holder, "received-reports-hint")));
            }
            inventory.setItem(SUMMARY, ItemBuilder.of(Material.BOOK, label(plugin, holder, "period-summary"),
                    label(plugin, holder, "summary-open")));
            if (!holder.readOnly) inventory.setItem(JUMP, ItemBuilder.of(Material.NAME_TAG,
                    label(plugin, holder, "jump-id"), label(plugin, holder, "jump-hint")));
        } else if (counts != null) {
            inventory.setItem(SUMMARY, ItemBuilder.of(Material.BOOK, label(plugin, holder, "period-summary"), period,
                    label(plugin, holder, "count-bans", "count", Integer.toString(counts.bans())),
                    label(plugin, holder, "count-mutes", "count", Integer.toString(counts.mutes())),
                    label(plugin, holder, "count-kicks", "count", Integer.toString(counts.kicks())),
                    label(plugin, holder, "count-notes", "count", Integer.toString(counts.notes())),
                    label(plugin, holder, "summary-scope")));
        }
    }

    static boolean canAct(FStaffCore plugin, UnifiedHistoryHolder holder) {
        return holder.selected != null && canManage(plugin, holder)
                && "active".equals(HistoryPresentation.state(holder.selected, System.currentTimeMillis()))
                && plugin.sanctions().matchesLive(holder.selected);
    }

    static void details(FStaffCore plugin, UnifiedHistoryHolder holder) {
        if (!StaffAuthorization.canView(holder.viewer, "fstaffmode.logs")) {
            holder.viewer.closeInventory(); return;
        }
        boolean editable = canAct(plugin, holder);
        holder.actionsVisible = editable;
        if (holder.stage == UnifiedHistoryHolder.Stage.CONFIRM && !editable) {
            holder.actionReason = null;
            holder.stage = UnifiedHistoryHolder.Stage.DETAIL;
            plugin.lang().send(holder.viewer, "history.stale");
        }
        Inventory prepared = Bukkit.createInventory(holder, 54);
        prepared.setItem(4, skull(plugin, holder));
        prepared.setItem(22, entryItem(plugin, holder, holder.selected));
        String position = holder.selectedIndex < 0 ? label(plugin, holder, "jump-result")
                : label(plugin, holder, "position", "index", Integer.toString(holder.selectedIndex + 1),
                "total", Integer.toString(holder.total));
        prepared.setItem(49, ItemBuilder.of(Material.BOOK, position,
                text(plugin, holder, "id-line", "id", holder.selected.kind() + "-" + holder.selected.id())));
        if (holder.stage == UnifiedHistoryHolder.Stage.DETAIL && holder.selectedIndex >= 0) {
            if (holder.selectedIndex > 0) prepared.setItem(48, ItemBuilder.of(Material.ARROW, label(plugin, holder, "previous-entry")));
            if (holder.selectedIndex + 1 < holder.total) prepared.setItem(50, ItemBuilder.of(Material.ARROW, label(plugin, holder, "next-entry")));
        }
        if (holder.stage == UnifiedHistoryHolder.Stage.CONFIRM) {
            var confirmationLore = new ArrayList<String>();
            confirmationLore.add(text(plugin, holder, "head-name", "player", name(holder.target)));
            confirmationLore.add(text(plugin, holder, "id-line", "id", holder.selected.kind() + "-" + holder.selected.id()));
            confirmationLore.add(text(plugin, holder, holder.revoke ? "action-revoke" : "action-edit"));
            confirmationLore.add(label(plugin, holder, "before", "reason", reasonPreview(plugin, holder, holder.selected.reason())));
            confirmationLore.add(label(plugin, holder, holder.revoke ? "revoke-note" : "after"));
            wrapped(plugin, holder, confirmationLore, "reason-line", "reason-line", holder.actionReason);
            prepared.setItem(30, item(plugin, holder, Material.LIME_CONCRETE, "confirm", confirmationLore.toArray(String[]::new)));
            prepared.setItem(32, item(plugin, holder, Material.RED_CONCRETE, "cancel"));
        } else if (editable) {
            prepared.setItem(30, item(plugin, holder, Material.REDSTONE, "revoke", text(plugin, holder, "action-hint")));
            prepared.setItem(32, item(plugin, holder, Material.WRITABLE_BOOK, "edit", text(plugin, holder, "action-hint")));
        } else prepared.setItem(40, item(plugin, holder, Material.GRAY_DYE, "read-only", text(plugin, holder, "read-only-hint")));
        prepared.setItem(45, holder.stage == UnifiedHistoryHolder.Stage.CONFIRM
                ? ItemBuilder.of(Material.ARROW, label(plugin, holder, "back-detail"))
                : item(plugin, holder, Material.ARROW, "back"));
        prepared.setItem(53, item(plugin, holder, Material.BARRIER, "close"));
        update(plugin, holder, prepared);
    }

    private static void update(FStaffCore plugin, UnifiedHistoryHolder holder, Inventory prepared) {
        GuiFrame.apply(prepared, material(plugin, "frame-material", Material.GRAY_STAINED_GLASS_PANE));
        HistoryGuiLayout.updateChanged(holder.inventory, prepared);
    }

    static boolean canManage(FStaffCore plugin, UnifiedHistoryHolder holder) {
        return !holder.readOnly && StaffAuthorization.canExecute(holder.viewer, "fstaffmode.sanciones")
                && StaffAuthorization.canExecute(holder.viewer, "fstaffmode.history.manage")
                && StaffAuthorization.canView(holder.viewer, "fstaffmode.logs")
                && plugin.getConfig().getBoolean("gui.history.allow-management", true);
    }

    private static ItemStack entryItem(FStaffCore plugin, UnifiedHistoryHolder holder, HistoryEntry entry) {
        long now = System.currentTimeMillis();
        String state = HistoryPresentation.state(entry, now);
        boolean detailed = holder.stage == UnifiedHistoryHolder.Stage.DETAIL || holder.stage == UnifiedHistoryHolder.Stage.CONFIRM;
        boolean stale = detailed && "active".equals(state) && canManage(plugin, holder) && !holder.actionsVisible;
        Material material = stale ? Material.GRAY_DYE : entry.kind() == HistoryEntry.Kind.NOTE ? Material.WRITABLE_BOOK
                : entry.kind() == HistoryEntry.Kind.KICK ? Material.FEATHER
                : state.equals("active") ? categoryMaterial(entry.kind()) : state.equals("legacy") ? Material.GRAY_DYE
                : state.equals("expired") ? Material.GLOWSTONE_DUST : Material.REDSTONE;
        var lore = new ArrayList<String>();
        lore.add(stale ? label(plugin, holder, "unverified")
                : styled(plugin, holder, "status-" + state, "status-line", "status", plain(plugin, holder, "status-" + state)));
        lore.add(text(plugin, holder, "id-line", "id", entry.kind() + "-" + entry.id()));
        String reasonKey = entry.kind() == HistoryEntry.Kind.NOTE ? "note-line" : "reason-line";
        if (detailed) {
            lore.add(""); lore.add(text(plugin, holder, "section-original"));
            wrapped(plugin, holder, lore, reasonKey, "reason-line", entry.reason());
        } else {
            lore.add(styled(plugin, holder, reasonKey, "reason-line", "reason", reasonPreview(plugin, holder, entry.reason())));
        }
        lore.add(styled(plugin, holder, "staff-line", "staff-line", "staff", staffName(entry.staffName())));
        lore.add(styled(plugin, holder, "date-line", "date-line", "date", date(entry.createdAt())));
        if (entry.kind() == HistoryEntry.Kind.BAN || entry.kind() == HistoryEntry.Kind.MUTE) {
            lore.add(styled(plugin, holder, entry.duration() == null ? "duration-permanent" : "duration-line", "duration-line",
                    "duration", entry.duration() == null ? plain(plugin, holder, "permanent") : entry.duration()));
            if (entry.expiresAt() > 0) lore.add(styled(plugin, holder, HistoryPresentation.expiryKey(state), "expiry-line", "date", date(entry.expiresAt())));
            String remaining = HistoryPresentation.remaining(entry, now);
            if (!stale && remaining != null) lore.add(text(plugin, holder, "remaining-line", "time", remaining));
            if ("IP".equals(entry.banKind())) lore.add(text(plugin, holder, "ip-line"));
        }
        if (detailed && entry.liftedBy() != null && !entry.liftedBy().isBlank()) {
            lore.add(""); lore.add(text(plugin, holder, "section-revocation"));
            lore.add(styled(plugin, holder, "revoked-by", "revoked-by", "staff", entry.liftedBy()));
            wrapped(plugin, holder, lore, "revoke-reason", "revoke-reason", entry.liftReason());
            lore.add(styled(plugin, holder, "revoked-date", "revoked-date", "date", date(entry.liftedAt())));
        }
        if (!detailed) {
            lore.add("");
            lore.add(text(plugin, holder, state.equals("active") && canManage(plugin, holder) ? "entry-manage-hint" : "entry-read-hint"));
        }
        return ItemBuilder.of(material, styled(plugin, holder, "entry-title-" + entry.kind().name().toLowerCase(java.util.Locale.ROOT), "entry-title",
                "category", plain(plugin, holder, categoryKey(entry.kind())), "id", Long.toString(entry.id())), lore.toArray(String[]::new));
    }

    private static ItemStack skull(FStaffCore plugin, UnifiedHistoryHolder holder) {
        var lore = new ArrayList<String>();
        lore.add(text(plugin, holder, "head-name", "player", name(holder.target)));
        lore.add(text(plugin, holder, "head-count", "count", Integer.toString(holder.total)));
        Player online = holder.target.getPlayer();
        lore.add(text(plugin, holder, "investigation", "state", plain(plugin, holder,
                online != null && plugin.investigation().isInvestigating(online) ? "state-yes" : "state-no")));
        if (holder.snapshot != null) {
            lore.add(text(plugin, holder, "snapshot-location", "location", holder.snapshot.locationText()));
            lore.add(text(plugin, holder, "snapshot-inventory", "inventory", holder.snapshot.inventoryText()));
            lore.add(text(plugin, holder, "snapshot-date", "date", date(holder.snapshot.createdAt())));
        }
        ItemStack stack = item(plugin, holder, Material.PLAYER_HEAD, "player-head", lore.toArray(String[]::new));
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        if (meta != null) { meta.setOwningPlayer(holder.target); stack.setItemMeta(meta); }
        return stack;
    }
    private static void navigation(FStaffCore plugin, UnifiedHistoryHolder holder, Inventory inventory, int page, int pages) {
        if (page > 1) inventory.setItem(47, ItemBuilder.of(Material.SPECTRAL_ARROW, label(plugin, holder, "first")));
        if (page < pages - 2) inventory.setItem(51, ItemBuilder.of(Material.SPECTRAL_ARROW, label(plugin, holder, "last")));
        if (page > 0) inventory.setItem(48, item(plugin, holder, Material.ARROW, "previous"));
        inventory.setItem(49, ItemBuilder.of(Material.CLOCK, text(plugin, holder, "page", "page", Integer.toString(page + 1), "pages", Integer.toString(pages)),
                label(plugin, holder, holder.stage == UnifiedHistoryHolder.Stage.FILTER ? "reasons" : "results",
                        "total", Integer.toString(holder.total)),
                text(plugin, holder, "refresh-hint")));
        if (page + 1 < pages) inventory.setItem(50, item(plugin, holder, Material.ARROW, "next"));
    }
    static String text(FStaffCore plugin, UnifiedHistoryHolder holder, String key, String... values) {
        return plugin.lang().text(holder.viewer, "history." + key, values);
    }
    private static String styled(FStaffCore plugin, UnifiedHistoryHolder holder, String key, String legacy, String... values) {
        String modern = "history.presentation." + key, old = "history." + legacy;
        boolean keepLegacy = plugin.lang().hasCustomText(holder.viewer, old) && !plugin.lang().hasCustomText(holder.viewer, modern);
        return plugin.lang().text(holder.viewer, keepLegacy ? old : modern, values);
    }
    private static void wrapped(FStaffCore plugin, UnifiedHistoryHolder holder, ArrayList<String> lore, String key, String legacy, String value) {
        var lines = HistoryPresentation.wrap(value, plugin.getConfig().getInt("gui.history.lore-line-width", 48));
        for (int i = 0; i < lines.size(); i++) lore.add(i == 0 ? styled(plugin, holder, key, legacy, "reason", lines.get(i))
                : text(plugin, holder, "text-continuation", "text", lines.get(i)));
    }
    private static ItemStack selected(FStaffCore plugin, ItemStack stack, boolean selected) {
        return selected && plugin.getConfig().getBoolean("gui.history.glow-selected", true) ? ItemBuilder.glow(stack) : stack;
    }
    private static ItemStack category(FStaffCore plugin, UnifiedHistoryHolder holder, HistoryEntry.Kind kind) {
        boolean active = holder.category == kind;
        return selected(plugin, item(plugin, holder, kind == null ? Material.CHEST : categoryMaterial(kind), kind == null ? "all" : categoryKey(kind),
                text(plugin, holder, active ? "selected" : "select"),
                holder.stage == UnifiedHistoryHolder.Stage.FILTER ? text(plugin, holder, "category-hint")
                        : label(plugin, holder, "quick-filter")), active);
    }
    private static String plain(FStaffCore plugin, UnifiedHistoryHolder holder, String key) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(plugin.lang().component(holder.viewer, "history." + key));
    }
    private static String categoryKey(HistoryEntry.Kind kind) { return "category-" + kind.name().toLowerCase(java.util.Locale.ROOT); }
    private static ItemStack item(FStaffCore plugin, UnifiedHistoryHolder holder, Material material, String key, String... lore) {
        return ItemBuilder.of(material, text(plugin, holder, key), lore);
    }
    private static Material categoryMaterial(HistoryEntry.Kind kind) {
        return switch (kind) { case BAN -> Material.IRON_BARS; case MUTE -> Material.NAME_TAG; case KICK -> Material.FEATHER; case NOTE -> Material.WRITABLE_BOOK; };
    }
    private static Material material(FStaffCore plugin, String key, Material fallback) {
        Material value = Material.matchMaterial(plugin.getConfig().getString("gui.history." + key, fallback.name()));
        return value != null && value.isItem() && !value.isAir() ? value : fallback;
    }
    private static String date(long millis) { return millis > 0 ? Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DATE) : "-"; }
    private static String name(OfflinePlayer player) { return player.getName() != null ? player.getName() : player.getUniqueId().toString().substring(0, 8); }
    private static String staffName(String value) {
        try { String name = Bukkit.getOfflinePlayer(java.util.UUID.fromString(value)).getName(); return name == null ? "-" : name; }
        catch (IllegalArgumentException | NullPointerException ignored) { return value == null ? "-" : value; }
    }
}
