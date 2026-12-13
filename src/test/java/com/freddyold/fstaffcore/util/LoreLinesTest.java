package com.freddyold.fstaffcore.util;

import java.util.ArrayList;
import org.junit.Test;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import static org.junit.Assert.*;

public class LoreLinesTest {
    @Test public void splitsLongTooltipWithoutLosingStylesOrSurrogates() {
        var lines = new ArrayList<Component>();
        String word = "🎁".repeat(40);
        LoreLines.append(lines, Component.text("Aviso ", NamedTextColor.GOLD).append(Component.text(word)));
        assertEquals(3, lines.size());
        assertEquals(word, PlainTextComponentSerializer.plainText().serialize(lines.get(1)) +
                PlainTextComponentSerializer.plainText().serialize(lines.get(2)));
        assertEquals(NamedTextColor.GOLD,lines.get(1).children().get(0).color());
    }
    @Test public void keepsBlankLinesAndIgnoresMarkupWidth() {
        var lines = new ArrayList<Component>();
        LoreLines.append(lines, Component.text("Estado\n\nListo"));
        assertEquals(3,lines.size());
        assertEquals("Listo",PlainTextComponentSerializer.plainText().serialize(lines.get(2)));
    }
}
