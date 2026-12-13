package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.util.GuiFrame;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/** Distribuye 28 entradas por pagina dentro de un inventario enmarcado de 6 filas. */
final class HistoryGuiLayout {

    static final int BACK_SLOT = 45;
    static final int PREVIOUS_SLOT = 48;
    static final int NEXT_SLOT = 50;

    private HistoryGuiLayout() {
    }

    /** Solo envia al cliente las casillas cuyo contenido cambio. */
    static void updateChanged(Inventory current, Inventory prepared) {
        for (int slot = 0; slot < current.getSize(); slot++) {
            ItemStack before = current.getItem(slot), after = prepared.getItem(slot);
            if (Objects.equals(before, after)) continue;
            // Conserva el fotograma actual al refrescar o cambiar de página.
            if ((!(current.getHolder() instanceof InvseeGUIHolder) || slot >= 45)
                    && GuiFrame.sameBase(before, after)) continue;
            current.setItem(slot, after);
        }
    }
}
