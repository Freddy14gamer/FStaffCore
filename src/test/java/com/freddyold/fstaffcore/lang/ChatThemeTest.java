package com.freddyold.fstaffcore.lang;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.Test;
import java.util.stream.Stream;
import static org.junit.Assert.*;

public class ChatThemeTest {
    private static Stream<Component> tree(Component c) {
        return Stream.concat(Stream.of(c), c.children().stream().flatMap(ChatThemeTest::tree));
    }

    @Test public void localizedGradientLeavesTheReceiptActionIntact() {
        var click = ClickEvent.runCommand("/misreportes #12");
        var body = Component.text("Caso #12").clickEvent(click);
        var spanish = ChatTheme.render("tracking.closed", true, body);
        var english = ChatTheme.render("tracking.closed", false, body);
        assertTrue(PlainTextComponentSerializer.plainText().serialize(spanish).startsWith("Reportes"));
        assertTrue(PlainTextComponentSerializer.plainText().serialize(english).startsWith("Reports"));
        assertTrue(tree(spanish).anyMatch(c -> click.equals(c.clickEvent())));
        assertTrue(tree(spanish).map(Component::color).filter(c -> c != null).distinct().count() > 3);
    }

    @Test public void errorsAndSuccessHaveDifferentGradientAnchors() {
        var text = Component.text("message");
        assertTrue(tree(ChatTheme.render("general.no-permission", false, text))
                .anyMatch(c -> TextColor.color(0xFF8D9B).equals(c.color())));
        assertTrue(tree(ChatTheme.render("sanctions.applied", false, text))
                .anyMatch(c -> TextColor.color(0x78E39B).equals(c.color())));
    }

    @Test public void privateAuthorGreetingIsNotRebranded() {
        var body = Component.text("Private signature").clickEvent(ClickEvent.suggestCommand("/fs help"));
        assertSame(body, ChatTheme.render("easteregg.cosmetics.join.message", true, body));
    }
}
