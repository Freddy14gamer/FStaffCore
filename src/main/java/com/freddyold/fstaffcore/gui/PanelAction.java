package com.freddyold.fstaffcore.gui;

import org.bukkit.Material;

/** Cada boton tiene una accion real; el texto y la posicion no deciden sus permisos. */
public enum PanelAction {
    FREEZE("freeze", "freeze", 10, Material.ICE), ANALYZER("analyzer", "analyzer", 11, Material.CLOCK),
    INVSEE("invsee", "invsee", 12, Material.CHEST), VANISH("vanish", "vanish", 13, Material.GRAY_DYE),
    SUPERVANISH("supervanish", "supervanish", 14, Material.ENDER_EYE), RANDOMTP("randomtp", "randomtp", 15, Material.ENDER_PEARL),
    SANCTIONS("sanctions", "sanciones", 16, Material.BOOK), HISTORY("history", "logs", 22, Material.ENDER_CHEST),
    REPORTS("reports", "use", 23, Material.BELL), SUPERVISION("supervision", "supervise", 24, Material.WRITTEN_BOOK),
    ESP("esp", "esp", 28, Material.ENDER_EYE), BUILD("build", "creative.interact", 29, Material.BRICKS),
    RANKS("ranks", "ranks", 30, Material.NAME_TAG), CONFIG("config", "config", 31, Material.COMPARATOR),
    DIAGNOSTICS("diagnostics", "diagnostics", 32, Material.REDSTONE_TORCH);

    public final String key, permission;
    public final int slot;
    public final Material material;
    PanelAction(String key, String permission, int slot, Material material) {
        this.key = key; this.permission = "fstaffmode." + permission; this.slot = slot; this.material = material;
    }
    public boolean readOnly() { return this == HISTORY || this == REPORTS || this == SUPERVISION || this == CONFIG || this == DIAGNOSTICS || this == RANKS || this == INVSEE || this == ANALYZER; }
}
