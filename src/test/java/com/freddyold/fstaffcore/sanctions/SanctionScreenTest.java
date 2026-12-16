package com.freddyold.fstaffcore.sanctions;

import be.seeseemelk.mockbukkit.MockBukkit;
import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.configuration.file.YamlConfiguration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import java.time.Instant;
import java.util.Date;
import org.junit.Test;
import static org.junit.Assert.*;

public class SanctionScreenTest {
    public static class TestPlugin extends FStaffCore {
        @Override public void installConfiguration(YamlConfiguration settings) {
            settings.set("metrics.enabled",false);
            super.installConfiguration(settings);
        }
    }

    @Test public void expiryAndPublicReasonAreRenderedInBothLocales() {
        var server=MockBukkit.mock();
        try {
            var plugin=MockBukkit.loadWith(TestPlugin.class,getClass().getResourceAsStream("/plugin.yml"));
            var player=server.addPlayer("Example");
            var plain=PlainTextComponentSerializer.plainText();
            var expiry=Date.from(Instant.parse("2027-01-02T03:04:00Z"));
            String es=plain.serialize(SanctionScreen.ban(plugin,player,"Regla del servidor",expiry));
            assertTrue(es.contains("ACCESO SUSPENDIDO"));
            assertTrue(es.contains("Regla del servidor"));
            assertTrue(es.contains("02/01/2027 03:04 UTC"));
            assertTrue(es.contains("Tiempo restante:"));
            assertFalse(es.contains("{remaining}"));
            assertFalse(es.contains("{expiry}"));
            String kick=plain.serialize(SanctionScreen.kick(plugin,player,"Aviso público"));
            assertTrue(kick.contains("EXPULSIÓN"));
            assertTrue(kick.contains("Aviso público"));
            assertFalse(kick.contains("UTC"));
            plugin.lang().setPlayerLanguage(player,"en");
            String en=plain.serialize(SanctionScreen.ban(plugin,player,"",null));
            assertTrue(en.contains("ACCESS BLOCKED"));
            assertTrue(en.contains("No public reason was provided."));
            assertFalse(en.contains("UTC"));
        } finally {
            MockBukkit.unmock();
        }
    }

    @Test public void recognizesOnlyPluginOwnedBansForReconnectPresentation() {
        assertTrue(SanctionLoginScreenListener.ownedSource("FStaffCore:00000000-0000-0000-0000-000000000001"));
        assertFalse(SanctionLoginScreenListener.ownedSource("Server"));
        assertFalse(SanctionLoginScreenListener.ownedSource("FStaffCore:external"));
        assertFalse(SanctionLoginScreenListener.ownedSource(null));
    }
    @Test public void countdownRoundsUpAndNeverShowsNegativeTime() {
        assertEquals("0s",SanctionScreen.remaining(500,500));
        assertEquals("0s",SanctionScreen.remaining(0,1));
        assertEquals("1s",SanctionScreen.remaining(1500,1000));
        assertEquals("2m 5s",SanctionScreen.remaining(125001,1000));
        assertEquals("1d 2h 0m",SanctionScreen.remaining(93600000,0));
    }
}
