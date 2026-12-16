package com.freddyold.fstaffcore.freeze;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;

public class FreezeSidebarFormatTest {
    @Test public void configurationKeepsBothLegacyColorsAndModernGradients() {
        var legacy=FreezeScoreboardManager.format("&bTiempo: &f{time}", "00:42");
        assertEquals("Tiempo: 00:42", PlainTextComponentSerializer.plainText().serialize(legacy));
        assertTrue(NamedTextColor.AQUA.equals(legacy.color()) || legacy.children().stream().anyMatch(c->NamedTextColor.AQUA.equals(c.color())));
        var gradient=FreezeScoreboardManager.format("<gradient:#FFD279:#FF8D9B>REVISIÓN</gradient>", "");
        assertEquals("REVISIÓN",PlainTextComponentSerializer.plainText().serialize(gradient));
        assertTrue(gradient.children().stream().map(c->c.color()).filter(c->c!=null).distinct().count()>2);
    }

    @Test public void timerShowsActualElapsedTimeAndDoesNotClaimAnReleaseTime() {
        assertEquals("00:00",FreezeScoreboardManager.formatDuration(-1));
        assertEquals("01:05",FreezeScoreboardManager.formatDuration(65_000));
        assertEquals("1:01:05",FreezeScoreboardManager.formatDuration(3_665_000));
    }

    @Test public void bilingualBundledSidebarIsShortAndIncludesTheTimerAndChatInstructions() throws Exception {
        for (String lang : new String[]{"es","en"}) {
            var yaml=new YamlConfiguration();
            try (var stream=getClass().getResourceAsStream("/lang/"+lang+".yml")) {
                assertNotNull(stream);
                yaml.load(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8));
            }
            assertTrue(yaml.getString("freeze-sidebar.title","").contains("<gradient:"));
            var lines=yaml.getStringList("freeze-sidebar.lines");
            assertTrue(lines.size()<=15);
            assertTrue(lines.stream().anyMatch(s->s.contains("{time}")));
            assertTrue(lines.stream().anyMatch(s->s.contains("chat")));
        }
    }
}
