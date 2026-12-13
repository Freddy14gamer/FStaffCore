package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.config.ConfigSetting;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;
import java.util.HashMap;
import java.util.Map;

/** Conserva la pantalla y la propuesta sin volver a abrir el inventario en cada clic. */
public final class ConfigGUIHolder implements FStaffGuiHolder {
    public enum Stage { CATEGORIES, GROUPS, CATEGORY, DETAIL, CHOICES, LIST, RECORD, CONFIRM }
    Stage stage;
    final Player staff;
    ConfigCategory category;
    Inventory inventory;
    int page, pages = 1;
    String search = "";
    String branch = "";
    ConfigTopic topic;
    boolean advanced, modifiedOnly;
    private Origin searchOrigin;
    private record Origin(Stage stage, ConfigCategory category, String branch, ConfigTopic topic,
                          boolean advanced, boolean modifiedOnly, int page) { }

    /** Una búsqueda nueva conserva su origen. Refinarla no crea una pila de búsquedas. */
    void globalSearch(String input, boolean modified) {
        if (searchOrigin == null)
            searchOrigin = new Origin(stage, category, branch, topic, advanced, modifiedOnly, page);
        search = input.strip();
        category = null;
        topic = null;
        branch = "";
        page = 0;
        advanced = true;
        modifiedOnly = modified;
        stage = Stage.CATEGORY;
    }

    boolean restoreSearchOrigin() {
        if (searchOrigin == null) return false;
        stage = searchOrigin.stage();
        category = searchOrigin.category();
        branch = searchOrigin.branch();
        topic = searchOrigin.topic();
        advanced = searchOrigin.advanced();
        modifiedOnly = searchOrigin.modifiedOnly();
        page = searchOrigin.page();
        search = "";
        searchOrigin = null;
        return true;
    }

    ConfigSetting setting;
    Object expected, proposed;
    boolean reload;
    Stage returnStage = Stage.CATEGORY;
    Stage selectorParent = Stage.CATEGORY;
    Stage cancelStage = Stage.CATEGORY;
    int changedIndex = -1;
    int choicePage, choicePages = 1, listIndex = -1;
    String choiceSearch = "";
    long lastClick, inputToken;
    final Map<Integer, ConfigSetting> entries = new HashMap<>();
    final Map<Integer, ConfigCategory> categories = new HashMap<>();
    final Map<Integer, ConfigTopic> topics = new HashMap<>();
    final Map<Integer, Object> choices = new HashMap<>();
    final Map<Integer, Integer> listEntries = new HashMap<>();
    final Map<Integer, Object> displayedValues = new HashMap<>();

    public ConfigGUIHolder(Stage stage, Player staff, ConfigCategory category) {
        this.stage = stage; this.staff = staff; this.category = category;
    }
    public Stage stage() { return stage; }
    public Player staff() { return staff; }
    public ConfigCategory category() { return category; }
    void setInventory(Inventory inventory) { this.inventory = inventory; }
    @Override public @NotNull Inventory getInventory() { return inventory; }
}
