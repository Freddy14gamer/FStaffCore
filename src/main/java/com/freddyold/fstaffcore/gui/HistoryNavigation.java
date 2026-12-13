package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.storage.HistoryRepository;
import java.util.List;

/** Los controles y el listener comparten la misma geometría. Índices absolutos desde cero. */
final class HistoryNavigation {
    private HistoryNavigation() {}

    static final List<Integer> TABS = List.of(1, 2, 3, 5, 6);
    static final int FIRST = 47, PREVIOUS = 48, REFRESH = 49, NEXT = 50, LAST = 51;

    static int destination(int slot, int page, int pages) {
        return switch (slot) {
            case FIRST -> page > 1 ? 0 : page;
            case PREVIOUS -> page > 0 ? page - 1 : page;
            case NEXT -> page < pages - 1 ? page + 1 : page;
            case LAST -> page < pages - 2 ? pages - 1 : page;
            default -> page;
        };
    }

    static int neighbor(int slot, int index, int total) {
        if (index < 0 || index >= total) return -1;
        if (slot == PREVIOUS && index > 0) return index - 1;
        if (slot == NEXT && index < total - 1) return index + 1;
        return -1;
    }

    static int absolute(int page, int slot) {
        int offset = GuiPage.index(slot);
        return offset < 0 ? -1 : page * HistoryRepository.PAGE_SIZE + offset;
    }

    static int pageOf(int index) { return index / HistoryRepository.PAGE_SIZE; }
    static int slotOf(int index) { return GuiPage.slot(index % HistoryRepository.PAGE_SIZE); }
}
