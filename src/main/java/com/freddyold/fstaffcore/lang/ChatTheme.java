package com.freddyold.fstaffcore.lang;

import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;

/** Chat-only visual hierarchy. Component styles and click/hover events survive recoloring. */
final class ChatTheme {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final TextColor TEXT = TextColor.color(0xECF0F8);
    private static final TextColor MUTED = TextColor.color(0xB8C4D8);
    private static final TextColor ACCENT = TextColor.color(0x6CE5F2);
    private static final TextColor SUCCESS = TextColor.color(0x78E39B);
    private static final TextColor WARN = TextColor.color(0xFFD279);
    private static final TextColor ERROR = TextColor.color(0xFF8D9B);
    private static final TextColor VIOLET = TextColor.color(0xC5AEFF);

    private ChatTheme() { }

    static Component render(String key, boolean spanish, Component body) {
        if (key.startsWith("easteregg.")) return body;
        Component clean = palette(body).colorIfAbsent(TEXT);
        String path = key.replaceFirst("^[^.]*\\.", "");
        if (Set.of("result-line", "action-row", "ranking-row", "audit-row", "note-row", "sessions", "elapsed",
                   "actions-label", "daily-sanctions").contains(path)) return Component.text("  · ", MUTED).append(clean);
        if (Set.of("config-editor.diag-compact", "config-editor.diag-ready", "config-editor.diag-failed").contains(key)
                || key.startsWith("tracking.page-")) return clean;
        if (key.startsWith("tracking.") && Set.of("pending", "resolved", "dismissed", "detail-date").contains(path)
                || key.startsWith("config-editor.diag-") && !Set.of("diag-title", "diag-ok", "diag-db-probe-error", "diag-warning").contains(path))
            return Component.text("  · ", MUTED).append(clean);
        String label = switch (key.split("\\.",2)[0]) {
            case "suite", "tracking", "submit-report", "report", "fs-inbox-features" -> spanish ? "Reportes" : "Reports";
            case "staffchat" -> "Staff";
            case "shift" -> spanish ? "Turno" : "Shift";
            case "history-review", "history-gui" -> spanish ? "Historial" : "History";
            case "sanctions", "sanction-wizard" -> spanish ? "Moderación" : "Moderation";
            case "freeze", "analyzer" -> spanish ? "Revisión" : "Review";
            case "supervision", "watch" -> spanish ? "Actividad" : "Activity";
            case "config-editor" -> spanish ? "Sistema" : "System";
            case "rank-editor", "ranks" -> spanish ? "Rangos" : "Ranks";
            default -> "FStaffCore";
        };
        TextColor tone = path.matches(".*(error|fail|invalid|blocked|cannot|denied|no-permission).*") ? ERROR
                : path.matches(".*(usage|warning|pending|prompt|expired|missing).*") ? WARN
                : path.matches(".*(saved|success|applied|enabled|resolved|snoozed).*") ? SUCCESS
                : key.startsWith("staffchat.") || key.startsWith("shift.") ? VIOLET : ACCENT;
        TextColor end = tone == ERROR ? TextColor.color(0xFFD0D8)
                : tone == WARN ? TextColor.color(0xFFE9BA)
                : tone == SUCCESS ? TextColor.color(0xC8FFD6)
                : tone == VIOLET ? TextColor.color(0xE4CEFF) : TextColor.color(0xD0F8FF);
        return Component.empty().append(MM.deserialize("<gradient:" + tone.asHexString() + ":" + end.asHexString()
                        + "><bold>" + label + "</bold></gradient>"))
                .append(Component.text("  ›  ", MUTED)).append(clean);
    }

    private static Component palette(Component value) {
        TextColor prior = value.color();
        TextColor mapped = prior;
        if (prior == NamedTextColor.WHITE) mapped = TEXT;
        else if (prior == NamedTextColor.GRAY || prior == NamedTextColor.DARK_GRAY) mapped = MUTED;
        else if (prior == NamedTextColor.AQUA || prior == NamedTextColor.DARK_AQUA || prior == NamedTextColor.BLUE) mapped = ACCENT;
        else if (prior == NamedTextColor.GREEN || prior == NamedTextColor.DARK_GREEN) mapped = SUCCESS;
        else if (prior == NamedTextColor.YELLOW || prior == NamedTextColor.GOLD) mapped = WARN;
        else if (prior == NamedTextColor.RED || prior == NamedTextColor.DARK_RED) mapped = ERROR;
        else if (prior == NamedTextColor.LIGHT_PURPLE || prior == NamedTextColor.DARK_PURPLE) mapped = VIOLET;
        if (mapped != prior) value = value.color(mapped);
        List<Component> children = value.children();
        return children.isEmpty() ? value : value.children(children.stream().map(ChatTheme::palette).toList());
    }
}
