package com.freddyold.fstaffcore.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.Test;
import static org.junit.Assert.*;

/** Un motivo malicioso no puede crear enlaces ni comandos en el chat. */
public class SafeMessageTest {
    @Test public void playerInputCannotInjectMiniMessageActions() {
        String injected = "<click:run_command:'/op Evil'>Click</click></red>";
        Component result = MiniMessage.miniMessage().deserialize(SafeMessage.format("<red>Reason: {reason}</red>", "reason", injected));
        assertEquals("Reason: " + injected, PlainTextComponentSerializer.plainText().serialize(result));
        noClick(result);
    }
    @Test public void replacementsDoNotRecursivelyExpandOtherPlaceholders() {
        assertEquals("{player} / Alex", SafeMessage.format("{reason} / {player}", "reason", "{player}", "player", "Alex"));
    }
    private void noClick(Component component) { assertNull(component.clickEvent()); component.children().forEach(this::noClick); }
}
