package com.freddyold.fstaffcore.freeze;

import be.seeseemelk.mockbukkit.MockBukkit;
import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;

public class FreezeReconnectTest {
    public static class TestPlugin extends FStaffCore {
        @Override public void installConfiguration(YamlConfiguration settings) {
            settings.set("metrics.enabled",false);
            settings.set("freeze-scoreboard.enabled",false);
            settings.set("freeze.sound-on-freeze","");
            settings.set("freeze.sound-on-unfreeze","");
            super.installConfiguration(settings);
        }
    }

    @Test public void disconnectKeepsTheReviewAndItsOwnerWithoutBanning() {
        var server=MockBukkit.mock();
        try {
            var plugin=MockBukkit.loadWith(TestPlugin.class,getClass().getResourceAsStream("/plugin.yml"));
            var staff=server.addPlayer("Moderator");
            staff.setOp(true);
            var target=server.addPlayer("Player");
            plugin.freeze().toggle(staff,target);
            assertTrue(plugin.freeze().isFrozen(target));
            plugin.freeze().handleDisconnect(target);
            plugin.freezeScoreboard().clearOnQuit(target);
            assertTrue(plugin.freeze().isFrozen(target));
            assertEquals(staff.getUniqueId(),plugin.freeze().frozenBy(target.getUniqueId()));
            assertFalse(target.isBanned());
            while (target.nextMessage()!=null) { }
            plugin.freeze().resumeOnJoin(target);
            assertTrue(target.nextMessage().contains("La revisión continúa"));
            plugin.freeze().toggle(staff,target);
            assertFalse(plugin.freeze().isFrozen(target));
        } finally { MockBukkit.unmock(); }
    }

    @Test public void serverOwnerCanChooseNotToResumeAReview() {
        var server=MockBukkit.mock();
        try {
            var plugin=MockBukkit.loadWith(TestPlugin.class,getClass().getResourceAsStream("/plugin.yml"));
            plugin.getConfig().set("freeze.keep-on-reconnect",false);
            var staff=server.addPlayer("Moderator");
            staff.setOp(true);
            var target=server.addPlayer("Player");
            plugin.freeze().toggle(staff,target);
            assertTrue(plugin.freeze().isFrozen(target));
            plugin.freeze().handleDisconnect(target);
            assertFalse(plugin.freeze().isFrozen(target));
            assertNull(plugin.freeze().frozenBy(target.getUniqueId()));
        } finally { MockBukkit.unmock(); }
    }
}
