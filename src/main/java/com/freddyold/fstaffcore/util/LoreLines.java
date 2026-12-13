package com.freddyold.fstaffcore.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import java.util.List;

/** Mantiene colores y estilos al partir ayudas extensas en renglones de inventario. */
final class LoreLines {
    private static final int WIDTH = 36;
    private LoreLines() {}

    static void append(List<Component> output, Component input) {
        String text = PlainTextComponentSerializer.plainText().serialize(input).replace("\r", "");
        if (text.codePointCount(0, text.length()) <= WIDTH && !text.contains("\n")) {
            output.add(input);
            return;
        }
        // Las traducciones del cliente y los iconos personalizados son indivisibles.
        if (!isText(input)) { output.add(input); return; }
        for (int start = 0; start <= text.length();) {
            int end = text.indexOf('\n', start);
            if (end < 0) end = text.length();
            boolean wrap = text.codePointCount(start, end) > WIDTH;
            if (wrap) {
                int cut = text.offsetByCodePoints(start, WIDTH);
                int gap = text.lastIndexOf(' ', cut);
                end = gap > start ? gap : cut;
            }
            var line = Component.text().decoration(TextDecoration.ITALIC, false);
            copy(line, input, Style.empty(), 0, start, end);
            output.add(line.build());
            if (end == text.length()) break;
            start = end + (!wrap || text.charAt(end) == ' ' ? 1 : 0);
        }
    }

    private static boolean isText(Component c) {
        if (!(c instanceof TextComponent)) return false;
        for (var child : c.children()) if (!isText(child)) return false;
        return true;
    }

    private static int copy(TextComponent.Builder line, Component c, Style parent, int pos, int from, int to) {
        var style = c.style().merge(parent, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        String part = ((TextComponent) c).content().replace("\r", "");
        int a = Math.max(0, from - pos);
        int b = Math.min(part.length(), to - pos);
        if (a < b) line.append(Component.text(part.substring(a, b), style));
        pos += part.length();
        for (var child : c.children()) {
            if (pos >= to) break;
            pos = copy(line, child, style, pos, from, to);
        }
        return pos;
    }
}
