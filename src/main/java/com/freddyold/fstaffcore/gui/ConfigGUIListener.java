package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.config.ConfigurationManager;
import com.freddyold.fstaffcore.config.ConfigControl;
import com.freddyold.fstaffcore.config.ConfigSetting;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Cada clic usa el valor mostrado; un cambio externo nunca se pisa a escondidas. */
public final class ConfigGUIListener implements Listener {
    private final FStaffCore plugin;
    public ConfigGUIListener(FStaffCore plugin) { this.plugin = plugin; }

    @EventHandler public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ConfigGUIHolder h)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player staff) || staff != h.staff || staff.getOpenInventory().getTopInventory() != h.inventory) return;
        if (!StaffAuthorization.canView(staff, "fstaffmode.config")) { staff.closeInventory(); return; }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 54 || !AdminMenu.accepts(event.getClick())) return;
        long now = System.nanoTime();
        if (now - h.lastClick < plugin.getConfig().getLong("gui.click-cooldown-ms", 250) * 1_000_000L) return;
        h.lastClick = now;
        if (slot == 53) { h.inputToken++; staff.closeInventory(); return; }
        if (slot == 45) { back(h); return; }
        if (slot == 47 && (h.stage == ConfigGUIHolder.Stage.CATEGORIES || h.stage == ConfigGUIHolder.Stage.CATEGORY)) {
            if (h.stage == ConfigGUIHolder.Stage.CATEGORIES) h.globalSearch("", true);
            else { h.modifiedOnly = !h.modifiedOnly; h.applyFilter = ""; h.page = 0; }
            ConfigGUI.render(plugin, h); return;
        }
        if (slot == 52 && (h.stage == ConfigGUIHolder.Stage.CATEGORIES || h.stage == ConfigGUIHolder.Stage.GROUPS || h.stage == ConfigGUIHolder.Stage.CATEGORY || h.stage == ConfigGUIHolder.Stage.CHOICES)) {
            boolean choices = h.stage == ConfigGUIHolder.Stage.CHOICES;
            if (event.isRightClick()) {
                if (choices) { h.choiceSearch = ""; h.choicePage = 0; }
                else if (!h.search.isEmpty()) { h.search = ""; h.page = 0; }
                ConfigGUI.render(plugin, h); return;
            }
            request(h, "friendly-search-prompt", false, input -> {
                if (!cancelled(input)) {
                    if (choices) { h.choiceSearch = input.trim(); h.choicePage = 0; }
                    else h.globalSearch(input, h.modifiedOnly);
                }
                reopen(h);
            }); return;
        }
        if (slot == 8 && h.stage == ConfigGUIHolder.Stage.CATEGORY && h.category == null && h.modifiedOnly) {
            h.applyFilter = ConfigGUI.nextApplyFilter(h.applyFilter, event.isRightClick());
            h.page = 0;
            ConfigGUI.render(plugin, h); return;
        }
        if (slot == 8 && (h.stage == ConfigGUIHolder.Stage.GROUPS || h.stage == ConfigGUIHolder.Stage.CATEGORY) && !h.advanced && h.category != null) {
            h.advanced = true; h.topic = null; h.page = 0; h.stage = ConfigGUIHolder.Stage.CATEGORY;
            ConfigGUI.render(plugin, h); return;
        }
        switch (h.stage) {
            case CATEGORIES -> {
                if (h.categories.containsKey(slot)) {
                    ConfigGUI.enterCategory(h, h.categories.get(slot));
                } else if (slot == 8 && mayEdit(staff)) { h.reload = true; h.cancelStage = h.returnStage = h.stage; h.stage = ConfigGUIHolder.Stage.CONFIRM; }
                else return;
            }
            case GROUPS -> {
                var topic = h.topics.get(slot); if (topic == null) return;
                h.page = 0;
                if (topic.key().equals("author-advanced")) { h.advanced = true; h.topic = null; h.stage = ConfigGUIHolder.Stage.CATEGORY; }
                else if (topic.branch()) { h.branch = topic.key(); h.topic = null; }
                else { h.topic = topic; h.stage = ConfigGUIHolder.Stage.CATEGORY; }
            }
            case CATEGORY -> {
                if (slot == 48 && h.page > 0) h.page--;
                else if (slot == 50 && h.page + 1 < h.pages) h.page++;
                else if (h.entries.containsKey(slot)) {
                    h.changedIndex = -1; h.selectorParent = h.stage;
                    h.setting = h.entries.get(slot); h.expected = h.displayedValues.get(slot); h.reload = false;
                    if (h.browseOnly() || event.isRightClick() || !h.setting.editable()
                            || !StaffAuthorization.canExecute(staff, "fstaffmode.config")) h.stage = ConfigGUIHolder.Stage.DETAIL;
                    else switch (ConfigControl.type(h.setting)) {
                        case TOGGLE -> propose(h, !Boolean.TRUE.equals(h.expected), ConfigGUIHolder.Stage.CATEGORY, false);
                        case CHOICE, POSITION -> { h.choicePage = 0; h.choiceSearch = ""; h.stage = ConfigGUIHolder.Stage.CHOICES; }
                        case LIST, RECORDS -> { h.choicePage = 0; h.stage = ConfigGUIHolder.Stage.LIST; }
                        default -> h.stage = ConfigGUIHolder.Stage.DETAIL;
                    }
                } else return;
            }
            case DETAIL -> {
                if (h.setting == null) return;
                if (slot == 51) {
                    String path = h.setting.path();
                    staff.sendMessage(plugin.lang().chatComponent(staff, "config-editor.ux-copy-path-message", "path", path)
                            .clickEvent(ClickEvent.copyToClipboard(path)));
                    return;
                }
                if (!mayEdit(staff) || !h.setting.editable()) return;
                if (slot == 41) { h.changedIndex = -1; propose(h, h.setting.defaultValue(), h.stage, true); }
                else if (ConfigControl.type(h.setting) == ConfigControl.Type.NUMBER && List.of(20, 24, 29, 33).contains(slot)) {
                    int steps = switch (slot) { case 20 -> -1; case 24 -> 1; case 29 -> -10; default -> 10; };
                    propose(h, ConfigControl.adjust(h.setting, (Number) h.expected, steps), h.stage, false);
                } else if (slot == (ConfigControl.type(h.setting) == ConfigControl.Type.NUMBER ? 31 : 30)) {
                    h.selectorParent = h.stage;
                    if (ConfigControl.type(h.setting) == ConfigControl.Type.TOGGLE) { propose(h, !Boolean.TRUE.equals(h.expected), h.stage, false); break; }
                    if (ConfigControl.type(h.setting) == ConfigControl.Type.CHOICE || ConfigControl.type(h.setting) == ConfigControl.Type.POSITION) {
                        h.choicePage = 0; h.choiceSearch = ""; h.stage = ConfigGUIHolder.Stage.CHOICES; break;
                    }
                    if (ConfigControl.type(h.setting) == ConfigControl.Type.LIST || ConfigControl.type(h.setting) == ConfigControl.Type.RECORDS) {
                        h.choicePage = 0; h.stage = ConfigGUIHolder.Stage.LIST; break;
                    }
                    request(h, h.setting.path().endsWith("-ticks") ? "seconds-input-prompt" : "input-prompt", true, input -> {
                        if (!cancelled(input)) {
                            try { propose(h, ConfigNumberInput.parse(h.setting, input), ConfigGUIHolder.Stage.DETAIL, true); }
                            catch (IllegalArgumentException error) { plugin.lang().send(staff, "config-editor.bad-input"); }
                        }
                        reopen(h);
                    }); return;
                } else return;
            }
            case CHOICES -> {
                if (slot == 48 && h.choicePage > 0) h.choicePage--;
                else if (slot == 50 && h.choicePage + 1 < h.choicePages) h.choicePage++;
                else if (h.choices.containsKey(slot) && mayEdit(staff)) propose(h, h.choices.get(slot), h.stage, false);
                else return;
            }
            case LIST -> {
                if (slot == 48 && h.choicePage > 0) h.choicePage--;
                else if (slot == 50 && h.choicePage + 1 < h.choicePages) h.choicePage++;
                else if (slot == 51 && mayEdit(staff)) { editEntry(h, -1); return; }
                else if (h.listEntries.containsKey(slot) && mayEdit(staff)) {
                    h.listIndex = h.listEntries.get(slot);
                    if (event.isRightClick()) removeEntry(h);
                    else if (h.setting.kind() == ConfigSetting.Kind.RECORDS) h.stage = ConfigGUIHolder.Stage.RECORD;
                    else { editEntry(h, h.listIndex); return; }
                } else return;
            }
            case RECORD -> {
                if (!mayEdit(staff)) return;
                if (slot == 40) removeEntry(h);
                else if (slot == 20 || slot == 24) {
                    String field = slot == 20 ? "internal" : "public";
                    request(h, "reason-" + field + "-prompt", true, input -> {
                        if (!cancelled(input)) {
                            var list = new ArrayList<Object>((List<?>) h.expected);
                            var original = (Map<?, ?>) list.get(h.listIndex);
                            var row = new java.util.LinkedHashMap<String, Object>();
                            original.forEach((key, value) -> row.put(key.toString(), value)); row.put(field, input.trim()); list.set(h.listIndex, row);
                            propose(h, list, ConfigGUIHolder.Stage.LIST, true);
                        }
                        reopen(h);
                    }); return;
                } else return;
            }
            case CONFIRM -> {
                if (slot != 40 || !event.isLeftClick() || !mayEdit(staff)) return;
                var affected = h.reload ? null : h.setting;
                var result = h.reload ? plugin.configuration().reload(staff) : plugin.configuration().change(staff, h.setting, h.expected, h.proposed);
                sendResult(plugin, staff, result);
                if (h.reload) { if (result.success()) { h.reload = false; h.stage = ConfigGUIHolder.Stage.CATEGORIES; } }
                else {
                    h.expected = plugin.getConfig().get(h.setting.path()); h.stage = h.returnStage;
                    if (result.success() && h.stage == ConfigGUIHolder.Stage.LIST && h.changedIndex >= 0)
                        h.choicePage = h.changedIndex / 28;
                }
                showFeedback(h, result, affected);
            }
            case RESULT -> { return; }
        }
        ConfigGUI.render(plugin, h);
    }

    private void propose(ConfigGUIHolder h, Object value, ConfigGUIHolder.Stage destination, boolean confirm) {
        if (ConfigGUI.sameValue(value, h.expected)) return;
        h.proposed = value; h.returnStage = destination; h.cancelStage = h.stage;
        if (value instanceof List<?> && h.expected instanceof List<?> old && destination == ConfigGUIHolder.Stage.LIST)
            h.changedIndex = h.listIndex < 0 ? old.size() : h.listIndex;
        if (confirm || ConfigControl.needsConfirmation(h.setting.path(), value)) { h.stage = ConfigGUIHolder.Stage.CONFIRM; return; }
        var result = plugin.configuration().change(h.staff, h.setting, h.expected, value);
        if (!result.success() || !result.message().equals("saved")) sendResult(plugin, h.staff, result);
        else plugin.lang().send(h.staff, "config-editor.friendly-changed", "name", plugin.lang().text(h.staff, "config-editor.settings." + h.setting.path()).replaceAll("<[^>]+>", ""), "value", value instanceof Boolean bool
                ? plugin.lang().text(h.staff, bool ? "config-editor.enabled-value" : "config-editor.disabled-value") : String.valueOf(value));
        h.expected = plugin.getConfig().get(h.setting.path()); h.stage = destination;
        showFeedback(h, result, h.setting);
    }

    private static void showFeedback(ConfigGUIHolder h, ConfigurationManager.Result result, ConfigSetting setting) {
        var feedback = ConfigGUIFeedback.forResult(result, setting);
        if (feedback == null) return;
        h.feedback = feedback;
        h.feedbackReturn = h.stage;
        h.stage = ConfigGUIHolder.Stage.RESULT;
    }

    private void removeEntry(ConfigGUIHolder h) {
        var entries = new ArrayList<Object>((List<?>) h.expected); entries.remove(h.listIndex);
        propose(h, entries, ConfigGUIHolder.Stage.LIST, true);
    }

    private void editEntry(ConfigGUIHolder h, int index) {
        h.listIndex = index;
        if (h.setting.kind() == ConfigSetting.Kind.RECORDS) {
            request(h, "reason-internal-prompt", true, internal -> {
                if (cancelled(internal)) { reopen(h); return; }
                request(h, "reason-public-prompt", true, pub -> {
                    if (!cancelled(pub)) {
                        var entries = new ArrayList<Object>((List<?>) h.expected);
                        entries.add(Map.of("internal", internal.trim(), "public", pub.trim())); propose(h, entries, ConfigGUIHolder.Stage.LIST, true);
                    }
                    reopen(h);
                });
            });
        } else request(h, "list-value-prompt", true, input -> {
            if (!cancelled(input)) {
                var entries = new ArrayList<Object>((List<?>) h.expected);
                if (index < 0) entries.add(input.trim()); else entries.set(index, input.trim());
                propose(h, entries, ConfigGUIHolder.Stage.LIST, true);
            }
            reopen(h);
        });
    }

    private void request(ConfigGUIHolder h, String key, boolean write, Consumer<String> callback) {
        long token = ++h.inputToken; h.staff.closeInventory();
        plugin.lang().send(h.staff, "config-editor." + key, "path", h.setting == null ? "" : h.setting.path());
        plugin.chatInput().request(h.staff, input -> {
            if (token != h.inputToken || !(write ? StaffAuthorization.canExecute(h.staff, "fstaffmode.config") : StaffAuthorization.canView(h.staff, "fstaffmode.config"))
                    || !GuiChatReturn.isPersonalInventory(h.staff.getOpenInventory().getType())) return;
            callback.accept(input);
        });
    }

    private void reopen(ConfigGUIHolder h) { ConfigGUI.render(plugin, h); h.staff.openInventory(h.inventory); }
    private void back(ConfigGUIHolder h) {
        h.inputToken++;
        if (h.stage == ConfigGUIHolder.Stage.RESULT) {
            h.stage = h.feedbackReturn;
            h.feedback = null;
            h.feedbackReturn = null;
            ConfigGUI.render(plugin, h); return;
        }
        if (h.stage == ConfigGUIHolder.Stage.CATEGORIES) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (StaffAuthorization.canView(h.staff, "fstaffmode.config") && h.staff.getOpenInventory().getTopInventory() == h.inventory) PanelGUI.openMain(plugin, h.staff);
            }); return;
        }
        if (h.stage == ConfigGUIHolder.Stage.CATEGORY && h.restoreSearchOrigin()) {
            ConfigGUI.render(plugin, h); return;
        }
        h.stage = switch (h.stage) {
            case GROUPS -> {
                if (!h.branch.isEmpty()) { h.branch = ""; yield ConfigGUIHolder.Stage.GROUPS; }
                h.category = null; yield ConfigGUIHolder.Stage.CATEGORIES;
            }
            case CATEGORY -> {
                h.search = ""; h.topic = null; h.page = 0; h.advanced = false; h.modifiedOnly = false; h.applyFilter = "";
                if (h.category == null || ConfigTopic.topics(h.category, h.branch).isEmpty()) { h.category = null; yield ConfigGUIHolder.Stage.CATEGORIES; }
                yield ConfigGUIHolder.Stage.GROUPS;
            }
            case RECORD -> ConfigGUIHolder.Stage.LIST;
            case CONFIRM -> h.cancelStage;
            case LIST, CHOICES -> h.selectorParent;
            default -> ConfigGUIHolder.Stage.CATEGORY;
        };
        h.reload = false; ConfigGUI.render(plugin, h);
    }
    private static boolean cancelled(String text) { return text.equalsIgnoreCase("cancel") || text.equalsIgnoreCase("cancelar"); }
    private boolean mayEdit(Player staff) {
        if (StaffAuthorization.canExecute(staff, "fstaffmode.config")) return true;
        plugin.lang().send(staff, "general.no-permission"); return false;
    }
    public static void sendResult(FStaffCore plugin, Player staff, ConfigurationManager.Result result) {
        plugin.lang().send(staff, "config-editor.result-" + result.message());
        result.issues().stream().limit(4).forEach(issue -> plugin.lang().send(staff, "config-editor.issue", "path", issue.path(), "rule", describeRule(plugin, staff, issue.rule())));
    }
    public static String describeRule(FStaffCore plugin, Player staff, String rule) {
        if (rule.startsWith("range:")) {
            String[] values = rule.split(":");
            return plugin.lang().text(staff, "config-editor.rules.range", "min", values[1], "max", values[2]);
        }
        String key = "config-editor.rules." + rule; String result = plugin.lang().text(staff, key);
        return result.equals(key) ? rule : result;
    }
}
