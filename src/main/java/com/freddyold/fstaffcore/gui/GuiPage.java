package com.freddyold.fstaffcore.gui;

/** La misma cuadricula evita paginas negativas y botones fuera del contenido. */
public record GuiPage(int page, int pages, int start, int end) {
    public static GuiPage of(int total, int requested) {
        int count = Math.max(0, total);
        int pages = Math.max(1, (int) (((long) count + 27) / 28));
        int page = Math.max(0, Math.min(requested, pages - 1));
        int start = page * 28;
        return new GuiPage(page, pages, start, (int) Math.min((long) start + 28, count));
    }
    public static int slot(int index) {
        if (index < 0 || index >= 28) throw new IllegalArgumentException("Indice fuera de la pagina.");
        return (1 + index / 7) * 9 + 1 + index % 7;
    }
    public static int index(int slot) {
        int row = slot / 9, col = slot % 9;
        return slot >= 0 && row >= 1 && row <= 4 && col >= 1 && col <= 7 ? (row - 1) * 7 + col - 1 : -1;
    }
}
