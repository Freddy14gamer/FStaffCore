package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.config.ConfigSetting;
import com.freddyold.fstaffcore.config.ConfigControl;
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

/** Interruptores directos y controles propios para numeros, listas y selectores. */
public final class ConfigGUI {
    private ConfigGUI() { }

    public static void openCategories(FStaffCore plugin, Player staff) {
        open(plugin, staff, null);
    }
    public static void openCategory(FStaffCore plugin, Player staff, ConfigCategory category) {
        open(plugin, staff, category);
    }
    private static void open(FStaffCore plugin, Player staff, ConfigCategory category) {
        if (!StaffAuthorization.canView(staff, "fstaffmode.config")) return;
        var holder = new ConfigGUIHolder(category == null ? ConfigGUIHolder.Stage.CATEGORIES : ConfigGUIHolder.Stage.CATEGORY, staff, category);
        holder.inventory = Bukkit.createInventory(holder, 54, plugin.lang().component(staff, "config-editor.title"));
        if (category != null) enterCategory(holder, category);
        render(plugin, holder);
        staff.openInventory(holder.inventory);
    }

    static void render(FStaffCore plugin, ConfigGUIHolder h) {
        Inventory next = Bukkit.createInventory(h, 54);
        h.entries.clear(); h.categories.clear(); h.topics.clear(); h.choices.clear(); h.listEntries.clear(); h.displayedValues.clear();
        next.setItem(4, button(plugin, h, Material.COMPARATOR, "header",
                text(plugin, h, "simple-overview"), breadcrumb(plugin, h),
                text(plugin, h, StaffAuthorization.canExecute(h.staff, "fstaffmode.config") ? "controls-enabled" : "read-only")));
        if (h.stage == ConfigGUIHolder.Stage.CATEGORIES) {
            var changed = new java.util.EnumMap<ConfigCategory, Integer>(ConfigCategory.class);
            for (var setting : plugin.configuration().schema().settings()) {
                if (visibleOnOrdinaryLists(setting.path(), false, "") && customized(setting, plugin.getConfig().get(setting.path())))
                    changed.merge(ConfigCategory.forPath(setting.path()), 1, Integer::sum);
            }
            modifiedButton(plugin, h, next, changed.values().stream().mapToInt(Integer::intValue).sum());
            var categories = ConfigCategory.values();
            for (int i = 0; i < categories.length; i++) {
                var category = categories[i]; int slot = categorySlot(i);
                h.categories.put(slot, category);
                next.setItem(slot, ItemBuilder.of(category.icon,
                        plugin.lang().text(h.staff, "config-editor.categories." + category.key()),
                        plugin.lang().text(h.staff, "config-editor.category-help." + category.key()),
                        AdminMenu.text(plugin, h.staff, "changed-count", "count", String.valueOf(changed.getOrDefault(category, 0))),
                        text(plugin, h, "open-category")));
            }
        } else if (h.stage == ConfigGUIHolder.Stage.RESULT && h.feedback != null) {
            renderFeedback(plugin, h, next);
        } else if (h.stage == ConfigGUIHolder.Stage.GROUPS) {
            var topics = ConfigTopic.topics(h.category, h.branch);
            for (int i = 0; i < topics.size(); i++) {
                var topic = topics.get(i); int slot = topics.size() <= 9 ? simpleSlot(i) : interior(i);
                h.topics.put(slot, topic);
                String title = topicTitle(plugin, h, topic);
                next.setItem(slot, ItemBuilder.of(topic.icon(), title,
                        text(plugin, h, topic.branch() ? "panel-group-help" : "small-group-help"), text(plugin, h, "open-category")));
            }
            next.setItem(8, button(plugin, h, Material.REDSTONE_TORCH, "advanced", text(plugin, h, "advanced-help")));
        } else if (h.stage == ConfigGUIHolder.Stage.CATEGORY) {
            var matches = entries(plugin, h);
            var modified = matches.stream().filter(s -> customized(s, plugin.getConfig().get(s.path()))).toList();
            modifiedButton(plugin, h, next, modified.size());
            var entries = h.modifiedOnly ? modified.stream()
                    .filter(setting -> h.applyFilter.isEmpty() || setting.applyMode().equals(h.applyFilter)).toList() : matches;
            var page = GuiPage.of(entries.size(), h.page);
            h.pages = page.pages(); h.page = page.page();
            int start = page.start();
            for (int i = start; i < Math.min(start + 28, entries.size()); i++) {
                ConfigSetting setting = entries.get(i); int slot = !h.advanced && h.search.isEmpty() && entries.size() <= 9 ? simpleSlot(i - start) : interior(i - start);
                h.entries.put(slot, setting);
                h.displayedValues.put(slot, plugin.getConfig().get(setting.path()));
                next.setItem(slot, settingItem(plugin, h, setting));
            }
            if (entries.isEmpty()) next.setItem(22, button(plugin, h, Material.BARRIER, "no-results"));
            if (h.page > 0) next.setItem(48, button(plugin, h, Material.ARROW, "previous"));
            if (h.page + 1 < h.pages) next.setItem(50, button(plugin, h, Material.ARROW, "next"));
            next.setItem(49, ItemBuilder.of(Material.PAPER, text(plugin, h, "page", "page", String.valueOf(h.page + 1), "pages", String.valueOf(h.pages)),
                    AdminMenu.text(plugin, h.staff, "results", "count", String.valueOf(entries.size())),
                    text(plugin, h, "search-value", "query", h.search.isEmpty() ? "-" : AdminMenu.compact(h.search, 42))));
            if (h.category == null && h.modifiedOnly) {
                next.setItem(8, button(plugin, h, Material.CLOCK, "ux-apply-filter", text(plugin, h,
                        h.applyFilter.isEmpty() ? "ux-apply-all" : "apply-" + h.applyFilter), text(plugin, h, "ux-apply-filter-hint")));
            } else if (!h.advanced && h.search.isEmpty()) {
                next.setItem(8, button(plugin, h, Material.REDSTONE_TORCH, "advanced", text(plugin, h, "advanced-help")));
            }
        } else if (h.stage == ConfigGUIHolder.Stage.CHOICES) {
            next.setItem(4, settingItem(plugin, h, h.setting));
            List<?> values = ConfigControl.type(h.setting) == ConfigControl.Type.POSITION ? ConfigControl.positions(h.setting.path())
                    : h.setting.path().equals("general.default-language") ? plugin.lang().availableLanguages().stream().sorted().toList()
                    : ConfigControl.choices(h.setting.path());
            boolean positions = ConfigControl.type(h.setting) == ConfigControl.Type.POSITION;
            String query = AdminMenu.normalized(h.choiceSearch);
            var filtered = values.stream().filter(v -> query.isEmpty() || (positions
                    ? String.valueOf(((Number) v).intValue() + 1).equals(query)
                    : AdminMenu.normalized(v.toString()).contains(query))).toList();
            GuiPage page = GuiPage.of(filtered.size(), h.choicePage); h.choicePage = page.page(); h.choicePages = page.pages();
            for (int i = page.start(); i < page.end(); i++) {
                Object value = filtered.get(i); int slot = GuiPage.slot(i - page.start());
                if (positions) slot = positionSlot(h.setting.path(), (int) value);
                boolean selected = sameValue(value, h.expected);
                boolean occupied = occupied(plugin, h.setting, value);
                if (!occupied) h.choices.put(slot, value);
                Material material = occupied ? Material.BARRIER : selected ? Material.LIME_CONCRETE
                        : h.setting.path().contains("sound") ? Material.NOTE_BLOCK : h.setting.path().endsWith("particle") ? Material.BLAZE_POWDER
                        : h.setting.path().equals("general.default-language") ? Material.BOOK : Material.PAPER;
                if (!occupied && value instanceof String name && (h.setting.path().endsWith("material") || h.setting.path().startsWith("vanish.dye-"))) material = Material.valueOf(name);
                String key = "config-editor.choice-labels." + value;
                String label = plugin.lang().text(h.staff, key);
                if (label.equals(key)) label = text(plugin, h, "choice-value", "value", value.toString().length() > 40 ? value.toString().substring(0, 37) + "..." : value.toString());
                var lore = new ArrayList<String>();
                if (positions) {
                    int index = (int) value;
                    label = AdminMenu.text(plugin, h.staff, "position", "slot", String.valueOf(index + 1));
                    lore.add(AdminMenu.text(plugin, h.staff, "row-column", "row", String.valueOf(index / 9 + 1),
                            "col", String.valueOf(index % 9 + 1)));
                } else lore.addAll(preview(value));
                lore.add(text(plugin, h, occupied ? "occupied" : selected ? "selected" : "choose-hint"));
                ItemStack item = ItemBuilder.of(material, label, lore.toArray(String[]::new));
                next.setItem(slot, selected && plugin.getConfig().getBoolean("gui.theme.glow-active", true) ? ItemBuilder.glow(item) : item);
            }
            if (filtered.isEmpty()) next.setItem(22, button(plugin, h, Material.BARRIER, "no-results"));
            pagination(plugin, h, next, h.choicePage, h.choicePages);
            next.setItem(52, button(plugin, h, Material.SPYGLASS, "search", text(plugin, h, "choice-search-hint"),
                    text(plugin, h, "search-value", "query", h.choiceSearch.isEmpty() ? "-" : AdminMenu.compact(h.choiceSearch, 42)),
                    AdminMenu.text(plugin, h.staff, "clear-search")));
        } else if (h.stage == ConfigGUIHolder.Stage.LIST) {
            List<?> list = h.expected instanceof List<?> entries ? entries : List.of();
            GuiPage page = GuiPage.of(list.size(), h.choicePage); h.choicePage = page.page(); h.choicePages = page.pages();
            for (int i = page.start(); i < page.end(); i++) {
                int slot = GuiPage.slot(i - page.start()); h.listEntries.put(slot, i);
                var lore = new ArrayList<>(preview(list.get(i))); lore.add(text(plugin, h, "list-entry-hint"));
                next.setItem(slot, ItemBuilder.of(Material.PAPER, text(plugin, h, "list-entry", "index", String.valueOf(i + 1)), lore.toArray(String[]::new)));
            }
            if (list.isEmpty()) next.setItem(22, ItemBuilder.of(Material.GRAY_DYE, AdminMenu.text(plugin, h.staff, "list-empty")));
            pagination(plugin, h, next, h.choicePage, h.choicePages);
            if (StaffAuthorization.canExecute(h.staff, "fstaffmode.config")) next.setItem(51, button(plugin, h, Material.EMERALD, "list-add"));
            next.setItem(4, settingItem(plugin, h, h.setting));
        } else if (h.stage == ConfigGUIHolder.Stage.RECORD && h.expected instanceof List<?> list && h.listIndex >= 0 && h.listIndex < list.size()) {
            if (list.get(h.listIndex) instanceof java.util.Map<?, ?> row) {
                next.setItem(20, ItemBuilder.of(Material.WRITABLE_BOOK, text(plugin, h, "reason-internal"), preview(row.get("internal")).toArray(String[]::new)));
                next.setItem(24, ItemBuilder.of(Material.BOOK, text(plugin, h, "reason-public"), preview(row.get("public")).toArray(String[]::new)));
                next.setItem(40, button(plugin, h, Material.REDSTONE, "list-remove"));
            }
        } else if (h.reload) {
            next.setItem(22, button(plugin, h, Material.RECOVERY_COMPASS, "reload-confirm", text(plugin, h, "reload-detail")));
            next.setItem(40, button(plugin, h, Material.LIME_CONCRETE, "confirm", AdminMenu.text(plugin, h.staff, "left-confirm")));
        } else if (h.setting != null) {
            next.setItem(22, settingItem(plugin, h, h.setting));
            if (h.stage == ConfigGUIHolder.Stage.DETAIL) {
                Object current = plugin.getConfig().get(h.setting.path());
                Object defaults = h.setting.defaultValue();
                String relation = text(plugin, h, sameValue(current, defaults) ? "ux-same-default" : "ux-diff-default");
                next.setItem(11, button(plugin, h, Material.PAPER, "current", safeComparison(plugin, h, current), relation));
                next.setItem(15, button(plugin, h, Material.MAP, "ux-bundled-default", safeComparison(plugin, h, defaults), relation));
                next.setItem(51, button(plugin, h, Material.NAME_TAG, "ux-copy-path", text(plugin, h, "ux-copy-path-hint")));
            }
            if (h.stage == ConfigGUIHolder.Stage.CONFIRM) {
                next.setItem(20, ItemBuilder.of(Material.PAPER, text(plugin, h, "current"), comparison(plugin, h, false)));
                next.setItem(24, ItemBuilder.of(Material.MAP, text(plugin, h, "proposed"), comparison(plugin, h, true)));
                next.setItem(40, button(plugin, h, Material.LIME_CONCRETE, "confirm", text(plugin, h, "backup-hint"),
                        text(plugin, h, ConfigControl.needsConfirmation(h.setting.path(), h.proposed) ? "sensitive-warning" : "review-warning"),
                        AdminMenu.text(plugin, h.staff, "left-confirm")));
            } else if (h.setting.editable() && StaffAuthorization.canExecute(h.staff, "fstaffmode.config")) {
                if (ConfigControl.type(h.setting) == ConfigControl.Type.NUMBER) {
                    int step = ConfigControl.step(h.setting);
                    next.setItem(20, button(plugin, h, Material.ARROW, "decrease", text(plugin, h, "amount", "amount", stepLabel(h.setting, step))));
                    next.setItem(24, button(plugin, h, Material.ARROW, "increase", text(plugin, h, "amount", "amount", stepLabel(h.setting, step))));
                    next.setItem(29, button(plugin, h, Material.REDSTONE, "decrease", text(plugin, h, "amount", "amount", stepLabel(h.setting, step * 10))));
                    next.setItem(33, button(plugin, h, Material.GLOWSTONE_DUST, "increase", text(plugin, h, "amount", "amount", stepLabel(h.setting, step * 10))));
                    next.setItem(31, button(plugin, h, Material.WRITABLE_BOOK, "custom-number"));
                } else next.setItem(30, button(plugin, h, Material.WRITABLE_BOOK, "edit"));
                next.setItem(41, button(plugin, h, Material.MILK_BUCKET, "reset", text(plugin, h, "reset-hint")));
            }
        }
        next.setItem(45, button(plugin, h, Material.ARROW, "back"));
        next.setItem(53, button(plugin, h, Material.BARRIER, "close"));
        if (h.stage == ConfigGUIHolder.Stage.CATEGORY || h.stage == ConfigGUIHolder.Stage.CATEGORIES || h.stage == ConfigGUIHolder.Stage.GROUPS)
            next.setItem(52, button(plugin, h, Material.SPYGLASS, "search", text(plugin, h, "friendly-search-hint"),
                    AdminMenu.text(plugin, h.staff, "clear-search")));
        if (h.stage == ConfigGUIHolder.Stage.CATEGORIES && StaffAuthorization.canExecute(h.staff, "fstaffmode.config"))
            next.setItem(8, button(plugin, h, Material.RECOVERY_COMPASS, "reload", text(plugin, h, "reload-detail")));
        GuiFrame.apply(next);
        // Solo envia los objetos que cambiaron; el marco no se repinta por completo.
        HistoryGuiLayout.updateChanged(h.inventory, next);
    }

    static boolean customized(ConfigSetting setting, Object value) {
        return setting.editable() && !sameValue(setting.defaultValue(), value);
    }

    /** La barra de nueve posiciones se presenta en una sola fila. El panel conserva su mapa real. */
    static int positionSlot(String path, int index) {
        return path.startsWith("kit.items.") ? 18 + index : index;
    }

    private static void modifiedButton(FStaffCore plugin, ConfigGUIHolder h, Inventory inv, int count) {
        var item = ItemBuilder.of(h.modifiedOnly ? Material.LIME_DYE : Material.FILLED_MAP,
                AdminMenu.text(plugin, h.staff, h.modifiedOnly ? "changed-active" : "changed-toggle"),
                AdminMenu.text(plugin, h.staff, "changed-count", "count", String.valueOf(count)),
                AdminMenu.text(plugin, h.staff, "changed-hint"));
        inv.setItem(47, item);
    }

    /** Para una edición individual interesa la fila afectada, incluso si está en la última página. */
    private static String[] comparison(FStaffCore p, ConfigGUIHolder h, boolean proposed) {
        Object value = proposed ? h.proposed : h.expected;
        if (!(value instanceof List<?> list)) {
            if (value instanceof Number) return new String[]{friendlyValue(p, h, h.setting, value)};
            return preview(value).toArray(String[]::new);
        }
        if (h.changedIndex < 0) return new String[]{friendlyValue(p, h, h.setting, value), text(p, h, "reset-hint")};
        int difference = ((List<?>) h.proposed).size() - ((List<?>) h.expected).size();
        var lines = new ArrayList<String>();
        lines.add(AdminMenu.text(p, h.staff, difference == 0 ? "modified" : difference > 0 ? "added" : "removed"));
        lines.add(AdminMenu.text(p, h.staff, "list-change", "index", String.valueOf(h.changedIndex + 1),
                "count", String.valueOf(list.size())));
        if (missingRow(proposed, difference) || h.changedIndex >= list.size())
            lines.add(AdminMenu.text(p, h.staff, "absent"));
        else lines.addAll(preview(list.get(h.changedIndex)));
        return lines.toArray(String[]::new);
    }

    static boolean missingRow(boolean proposed, int sizeDelta) {
        return proposed ? sizeDelta < 0 : sizeDelta > 0;
    }

    private static void pagination(FStaffCore p, ConfigGUIHolder h, Inventory inv, int page, int pages) {
        if (page > 0) inv.setItem(48, button(p, h, Material.ARROW, "previous"));
        if (page + 1 < pages) inv.setItem(50, button(p, h, Material.ARROW, "next"));
        inv.setItem(49, ItemBuilder.of(Material.PAPER, text(p, h, "page", "page", String.valueOf(page + 1), "pages", String.valueOf(pages))));
    }

    static boolean sameValue(Object a, Object b) {
        return a instanceof Number x && b instanceof Number y ? Double.compare(x.doubleValue(), y.doubleValue()) == 0 : java.util.Objects.equals(a, b);
    }

    static boolean occupied(FStaffCore p, ConfigSetting setting, Object value) {
        if (!(value instanceof Integer slot) || !setting.path().endsWith(".slot")) return false;
        String parent = setting.path().substring(0, setting.path().lastIndexOf('.'));
        String root = parent.substring(0, parent.lastIndexOf('.'));
        var section = p.getConfig().getConfigurationSection(root);
        if (section == null) return false;
        return section.getKeys(false).stream().anyMatch(key -> !parent.equals(root + "." + key)
                && section.getBoolean(key + ".enabled", true) && section.getInt(key + ".slot", -1) == slot);
    }

    private static ItemStack settingItem(FStaffCore plugin, ConfigGUIHolder h, ConfigSetting s) {
        Object value = plugin.getConfig().get(s.path());
        Material material = !s.editable() ? Material.BEDROCK : s.kind() == ConfigSetting.Kind.BOOLEAN
                ? Boolean.TRUE.equals(value) ? Material.LIME_DYE : Material.GRAY_DYE
                : s.kind() == ConfigSetting.Kind.INTEGER || s.kind() == ConfigSetting.Kind.DECIMAL ? Material.REPEATER
                : s.kind() == ConfigSetting.Kind.LIST || s.kind() == ConfigSetting.Kind.RECORDS ? Material.BOOK : Material.NAME_TAG;
        var lore = new ArrayList<String>();
        String descriptionKey = "config-editor.descriptions." + s.path();
        String description = plugin.lang().text(h.staff, descriptionKey);
        if (description.equals(descriptionKey) && (s.path().startsWith("gui.panel.buttons.") || s.path().startsWith("kit.items."))) {
            String field = s.path().substring(s.path().lastIndexOf('.') + 1);
            descriptionKey = "config-editor.field-help." + field; description = plugin.lang().text(h.staff, descriptionKey);
        }
        if (!description.equals(descriptionKey)) lore.add(description);
        if (s.kind() == ConfigSetting.Kind.BOOLEAN) lore.add(text(plugin, h, Boolean.TRUE.equals(value) ? "toggle-on" : "toggle-off"));
        else lore.add(friendlyValue(plugin, h, s, value));
        if (customized(s, value)) {
            lore.add(AdminMenu.text(plugin, h.staff, "changed"));
            if (!(s.defaultValue() instanceof List<?>) && (h.modifiedOnly || h.stage == ConfigGUIHolder.Stage.DETAIL)) {
                String raw = String.valueOf(s.defaultValue());
                if (s.defaultValue() instanceof Number n) {
                    if (s.path().endsWith("-ticks")) raw = number(n.doubleValue() / 20) + " s";
                    if (s.path().endsWith(".slot")) raw = String.valueOf(n.intValue() + 1);
                }
                lore.add(AdminMenu.text(plugin, h.staff, "default-value", "value", AdminMenu.compact(raw, 36)));
            }
        }
        String parent = s.path().startsWith("easter-egg.freddyold-") && !s.path().equals("easter-egg.freddyold-enabled") ? "easter-egg.freddyold-enabled"
                : s.path().startsWith("freeze.disconnect-ban.") && !s.path().endsWith(".enabled") ? "freeze.disconnect-ban.enabled"
                : s.path().equals("vanish.silent-peek.chat-notification") ? "vanish.silent-peek.enabled"
                : s.path().equals("gui.auto-refresh.interval-ticks") ? "gui.auto-refresh.enabled" : null;
        if (parent != null && !plugin.getConfig().getBoolean(parent, true)) lore.add(text(plugin, h, "parent-disabled"));
        lore.add("");
        lore.add(plugin.lang().text(h.staff, "config-editor.apply-" + s.applyMode()));
        boolean editable = s.editable() && StaffAuthorization.canExecute(h.staff, "fstaffmode.config");
        if (h.browseOnly()) lore.add(text(plugin, h, "ux-browse-detail"));
        else {
            lore.add(text(plugin, h, !s.editable() ? "fixed" : !editable ? "read-only" : "control-" + ConfigControl.type(s).name().toLowerCase(java.util.Locale.ROOT)));
            if (editable && h.stage == ConfigGUIHolder.Stage.CATEGORY) lore.add(text(plugin, h, "reset-detail-hint"));
        }
        if (h.advanced || h.stage == ConfigGUIHolder.Stage.DETAIL) {
            lore.add(text(plugin, h, "path", "path", s.path()));
            if (value instanceof Number && !s.path().endsWith(".slot")) {
                double[] range = com.freddyold.fstaffcore.config.ConfigurationSchema.range(s.path());
                if (s.path().endsWith("-ticks")) range = new double[]{range[0] / 20, range[1] / 20};
                lore.add(text(plugin, h, "accepted-range", "min", number(range[0]), "max", number(range[1])));
            }
        }
        String label = settingLabel(plugin, h, s);
        ItemStack item = ItemBuilder.of(material, label, lore.toArray(String[]::new));
        return Boolean.TRUE.equals(value) && plugin.getConfig().getBoolean("gui.theme.glow-active", true) ? ItemBuilder.glow(item) : item;
    }

    static List<String> preview(Object value) {
        String raw = String.valueOf(value);
        if (raw.isEmpty()) raw = "\"\"";
        return HistoryPresentation.wrap(raw.replace("\n", " "), 48).stream()
                .map(line -> "<gray>" + ItemBuilder.escape(line) + "</gray>").toList();
    }

    static int interior(int index) { return (1 + index / 7) * 9 + 1 + index % 7; }
    static int simpleSlot(int index) { return new int[]{20, 22, 24, 29, 31, 33, 38, 40, 42}[index]; }
    static int categorySlot(int index) { return new int[]{10, 12, 14, 16, 19, 21, 23, 25, 28, 30, 32, 34, 40}[index]; }
    static void enterCategory(ConfigGUIHolder h, ConfigCategory category) {
        h.category = category; h.topic = null; h.branch = ""; h.advanced = false; h.modifiedOnly = false; h.applyFilter = ""; h.search = ""; h.page = 0;
        h.stage = ConfigTopic.topics(category, "").isEmpty() ? ConfigGUIHolder.Stage.CATEGORY : ConfigGUIHolder.Stage.GROUPS;
    }
    static List<ConfigSetting> entries(FStaffCore plugin, ConfigGUIHolder h) {
        return plugin.configuration().schema().settings().stream()
                .filter(s -> h.category == null || ConfigCategory.forPath(s.path()) == h.category)
                .filter(s -> h.advanced || s.editable())
                .filter(s -> visibleOnOrdinaryLists(s.path(), h.advanced, h.search))
                .filter(s -> h.advanced || h.topic == null || h.topic.accepts(s))
                .filter(s -> h.search.isBlank() || matches(h.search, s.path(), settingLabel(plugin, h, s),
                        settingDescription(plugin, h, s),
                        text(plugin, h, "categories." + ConfigCategory.forPath(s.path()).key())))
                .toList();
    }

    static boolean visibleOnOrdinaryLists(String path, boolean advanced, String query) {
        if (!path.startsWith("easter-egg.freddyold-") || advanced) return true;
        return path.equalsIgnoreCase(query.strip());
    }

    private static String settingDescription(FStaffCore plugin, ConfigGUIHolder h, ConfigSetting setting) {
        String key = "descriptions." + setting.path();
        String description = text(plugin, h, key);
        return description.equals("config-editor." + key) ? "" : description;
    }

    static boolean matches(String query, String... fields) {
        String terms = AdminMenu.normalized(query);
        if (terms.isEmpty()) return true;
        String indexed = AdminMenu.normalized(String.join(" ", fields));
        return java.util.Arrays.stream(terms.split(" ")).allMatch(indexed::contains);
    }

    static String nextApplyFilter(String mode, boolean backwards) {
        List<String> modes = List.of("", "live", "kit", "restart");
        return modes.get(Math.floorMod(modes.indexOf(mode) + (backwards ? -1 : 1), modes.size()));
    }

    private static String settingLabel(FStaffCore plugin, ConfigGUIHolder h, ConfigSetting setting) {
        String key = "config-editor.settings." + setting.path();
        if (setting.path().startsWith("easter-egg.freddyold-")) {
            String cosmetic = "config-editor.cosmetic-labels." + setting.path().substring("easter-egg.freddyold-".length());
            if (!plugin.lang().text(h.staff, cosmetic).equals(cosmetic)) key = cosmetic;
        }
        String localized = plugin.lang().text(h.staff, key);
        return localized.equals(key) ? "<white>" + ItemBuilder.escape(setting.path()) + "</white>" : localized;
    }

    private static String safeComparison(FStaffCore plugin, ConfigGUIHolder h, Object value) {
        if (value instanceof List<?> list) return text(plugin, h, "ux-list-total", "count", Integer.toString(list.size()));
        if (value instanceof Boolean bool) return text(plugin, h, bool ? "enabled-value" : "disabled-value");
        if (value instanceof Number) return friendlyValue(plugin, h, h.setting, value);
        if (value == null) return text(plugin, h, "ux-unavailable-value");
        if (ConfigControl.type(h.setting) == ConfigControl.Type.CHOICE) return friendlyValue(plugin, h, h.setting, value);
        return text(plugin, h, "ux-hidden-text");
    }

    private static void renderFeedback(FStaffCore plugin, ConfigGUIHolder h, Inventory next) {
        ConfigGUIFeedback feedback = h.feedback;
        next.setItem(4, button(plugin, h, Material.WRITTEN_BOOK, "ux-result-title", text(plugin, h, feedback.message())));
        if (feedback.ruleGroups().isEmpty()) {
            ConfigCategory affected = feedback.affectedCategory();
            if (affected == null) next.setItem(22, button(plugin, h, Material.PAPER, "ux-result-general"));
            else next.setItem(22, ItemBuilder.of(affected.icon, text(plugin, h, "categories." + affected.key())));
            return;
        }
        int index = 0;
        for (var entry : feedback.ruleGroups().entrySet()) {
            ConfigCategory category = entry.getKey();
            var lore = new ArrayList<String>();
            lore.add(text(plugin, h, "ux-rule-count", "count", Integer.toString(entry.getValue().size())));
            var unique = entry.getValue().stream().distinct().toList();
            unique.stream().limit(4).map(rule -> ConfigGUIListener.describeRule(plugin, h.staff, rule)).forEach(lore::add);
            if (unique.size() > 4) lore.add(text(plugin, h, "ux-more-rules", "count", Integer.toString(unique.size() - 4)));
            next.setItem(categorySlot(index++), ItemBuilder.of(category.icon, text(plugin, h, "categories." + category.key()), lore.toArray(String[]::new)));
        }
    }

    private static String number(double value) { return value == Math.rint(value) ? String.valueOf((long)value) : String.valueOf(value); }
    private static String stepLabel(ConfigSetting s, int step) { return s.path().endsWith("-ticks") ? number(step / 20.0) + " s" : String.valueOf(step); }
    private static String friendlyValue(FStaffCore p, ConfigGUIHolder h, ConfigSetting s, Object value) {
        String display;
        if (value instanceof List<?> list) return text(p, h, "list-count", "count", String.valueOf(list.size()));
        if (value instanceof Number n && s.path().endsWith("-ticks")) display = number(n.doubleValue() / 20) + " s";
        else if (value instanceof Number n && s.path().endsWith("-seconds")) display = number(n.doubleValue()) + " s";
        else if (value instanceof Number n && s.path().endsWith("-ms")) display = number(n.doubleValue()) + " ms";
        else if (value instanceof Number n && s.path().endsWith("-blocks")) display = number(n.doubleValue()) + " " + text(p, h, "blocks-unit");
        else if (value instanceof Number n && s.path().endsWith(".slot")) return text(p, h, "slot-human", "slot", String.valueOf(n.intValue() + 1));
        else if (String.valueOf(value).isEmpty()) return text(p, h, "automatic-value");
        else {
            String key = "config-editor.choice-labels." + value;
            String label = p.lang().text(h.staff, key);
            if (!label.equals(key)) return label;
            display = String.valueOf(value);
        }
        return text(p, h, "friendly-value", "value", AdminMenu.compact(display, 48));
    }
    private static String breadcrumb(FStaffCore p, ConfigGUIHolder h) {
        if (h.category == null) return text(p, h, h.search.isEmpty() ? "home-help" : "search-results-help");
        String result = p.lang().text(h.staff, "config-editor.categories." + h.category.key());
        if (!h.branch.isEmpty()) result += " <dark_gray>→</dark_gray> " + text(p, h, "topics." + h.branch);
        if (h.topic != null) result += " <dark_gray>→</dark_gray> " + topicTitle(p, h, h.topic);
        return result;
    }
    private static String topicTitle(FStaffCore p, ConfigGUIHolder h, ConfigTopic topic) {
        return topic.key().startsWith("panel-") && !topic.key().equals("panel-title")
                ? p.lang().text(h.staff, "dashboard.buttons." + topic.key().substring(6) + ".name")
                : text(p, h, "topics." + topic.key());
    }
    static String text(FStaffCore plugin, ConfigGUIHolder h, String key, String... values) {
        return plugin.lang().text(h.staff, "config-editor." + key, values);
    }
    private static ItemStack button(FStaffCore p, ConfigGUIHolder h, Material m, String key, String... lore) {
        return ItemBuilder.of(m, text(p, h, key), lore);
    }
}
