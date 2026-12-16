package com.freddyold.fstaffcore.staff.shift;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

enum ShiftChecklist {
    INBOX, FOLLOWUP, HANDOFF;

    String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    static Optional<ShiftChecklist> parse(String input) {
        return Arrays.stream(values()).filter(item -> item.key().equalsIgnoreCase(input)).findFirst();
    }

    static List<String> keys() {
        return Arrays.stream(values()).map(ShiftChecklist::key).toList();
    }
}
