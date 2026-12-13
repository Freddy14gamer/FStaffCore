package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.storage.HistoryEntry;
import java.util.ArrayList;
import java.util.List;

/** Separa el estado real de la fecha en que la sancion debia terminar. */
final class HistoryPresentation {
    private HistoryPresentation() { }

    static String state(HistoryEntry entry, long now) {
        if (entry.kind() == HistoryEntry.Kind.KICK || entry.kind() == HistoryEntry.Kind.NOTE) return "recorded";
        if (!entry.active()) return entry.liftedBy() == null || entry.liftedBy().isBlank() ? "expired" : "revoked";
        if (entry.expiresAt() > 0 && entry.expiresAt() <= now) return "expired";
        return entry.editable() ? "active" : "legacy";
    }

    static String expiryKey(String state) {
        return switch (state) {
            case "revoked" -> "expiry-cancelled";
            case "expired" -> "expiry-ended";
            default -> "expiry-line";
        };
    }

    static String remaining(HistoryEntry entry, long now) {
        if (!state(entry, now).equals("active") || entry.expiresAt() <= 0) return null;
        long seconds = (entry.expiresAt() - now) / 1000;
        if ((entry.expiresAt() - now) % 1000 != 0) seconds++;
        long days = seconds / 86400, hours = seconds / 3600 % 24, minutes = seconds / 60 % 60;
        return (days > 0 ? days + "d " : "") + (days > 0 || hours > 0 ? hours + "h " : "")
                + (days > 0 || hours > 0 || minutes > 0 ? minutes + "m " : "") + seconds % 60 + "s";
    }

    static String preview(String text, int width) {
        var lines = wrap(text, width);
        return lines.get(0) + (lines.size() > 1 ? "…" : "");
    }

    /** Los motivos largos se reparten sin interpretar sus etiquetas como formato. */
    static List<String> wrap(String text, int requestedWidth) {
        int width = Math.max(24, Math.min(96, requestedWidth));
        String clean = text == null || text.isBlank() ? "-" : text.replaceAll("[\\p{Cntrl}\\s]+", " ").trim();
        if (clean.isEmpty()) clean = "-";
        List<String> lines = new ArrayList<>();
        while (!clean.isEmpty() && lines.size() < 8) {
            int length = clean.codePointCount(0, clean.length());
            if (length <= width) { lines.add(clean); clean = ""; break; }
            int end = clean.offsetByCodePoints(0, width);
            int space = clean.lastIndexOf(' ', end);
            if (space > 0) end = space;
            lines.add(clean.substring(0, end));
            clean = clean.substring(end).stripLeading();
        }
        if (!clean.isEmpty()) lines.set(lines.size() - 1, lines.get(lines.size() - 1) + "...");
        return List.copyOf(lines);
    }
}
