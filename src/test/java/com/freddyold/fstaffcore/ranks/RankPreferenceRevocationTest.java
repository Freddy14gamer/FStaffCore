package com.freddyold.fstaffcore.ranks;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.entity.PlayerMock;
import com.freddyold.fstaffcore.FStaffCore;
import net.luckperms.api.event.EventBus;
import net.luckperms.api.event.EventSubscription;
import net.luckperms.api.event.user.UserDataRecalculateEvent;
import net.luckperms.api.model.user.User;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.Assert.*;

public class RankPreferenceRevocationTest {
    private static final String STAFF_ACCESS = "fstaffmode.use";
    private static final String STAFF = "TestStaff", GUEST = "TestGuest";
    private ServerMock server;
    private FStaffCore plugin;
    private RankProvider ranks;

    public static class OfflineTestPlugin extends FStaffCore {
        @Override public void installConfiguration(YamlConfiguration settings) {
            settings.set("metrics.enabled", false);
            settings.set("general.default-language", "es");
            super.installConfiguration(settings);
        }
    }

    @Before public void setup() {
        server = MockBukkit.mock();
        plugin = MockBukkit.loadWith(OfflineTestPlugin.class, getClass().getResourceAsStream("/plugin.yml"));
        ranks = plugin.ranks().provider();
        ranks.createRank(STAFF, null);
        ranks.createRank(GUEST, null);
        ranks.addPermission(STAFF, STAFF_ACCESS, null);
    }

    @After public void cleanup() { MockBukkit.unmock(); }

    @Test public void onlineDownrankChecksRemainingPermissionBeforeErasingThePreference() {
        var player = staff("OnlineStaff");
        ranks.assignPlayerPermission(player.getUniqueId(), player.getName(), STAFF_ACCESS, null, null);
        assign(player, GUEST);
        assertTrue(player.hasPermission(STAFF_ACCESS));
        assertTrue(Files.isRegularFile(file(player)));
        assertEquals("en", plugin.lang().getPlayerLanguage(player));
        // Replace that grant with one already expired. No periodic reconciliation tick has run.
        ranks.assignPlayerPermission(player.getUniqueId(), player.getName(), STAFF_ACCESS, -1L, null);
        assertFalse(player.hasPermission(STAFF_ACCESS));
        assertFalse(Files.exists(file(player)));
        assertEquals("es", plugin.lang().getPlayerLanguage(player));
    }

    @Test public void standaloneDeletesOfflinePreferencesOnlyWhenNoOtherKnownAccessRemains() {
        var removed = staff("RemovedStaff");
        var op = staff("OpStaff");
        var extra = staff("ExtraStaff");
        op.setOp(true);
        ranks.assignPlayerPermission(extra.getUniqueId(), extra.getName(), STAFF_ACCESS, null, null);
        for (var actor : new PlayerMock[] {removed, op, extra}) assertTrue(actor.disconnect());
        ranks.deleteRank(STAFF, null);
        assertFalse(Files.exists(file(removed)));
        assertTrue(Files.isRegularFile(file(op)));
        assertTrue(Files.isRegularFile(file(extra)));
    }

    @Test public void externalPermissionUncertaintyDefersOfflineErasureUntilJoin() {
        var external = MockBukkit.createMockPlugin("ExternalPermissionPlugin");
        assertTrue(external.isEnabled());
        var staff = staff("DeferredStaff");
        assertTrue(staff.disconnect());
        ranks.removePermission(STAFF, STAFF_ACCESS, null);
        assertTrue(Files.isRegularFile(file(staff)));
        assertTrue(staff.reconnect());
        assertFalse(staff.hasPermission(STAFF_ACCESS));
        assertFalse(Files.exists(file(staff)));
        assertEquals("es", plugin.lang().getPlayerLanguage(staff));
    }

    @SuppressWarnings("unchecked")
    @Test public void luckPermsSignalsFromAWorkerAndBukkitReconcilesOnTheServerTick() {
        var closed = new AtomicBoolean();
        var callback = new AtomicReference<Consumer<UserDataRecalculateEvent>>();
        var subscription = proxy(EventSubscription.class, (object, method, args) -> {
            if (!method.getName().equals("close")) throw new UnsupportedOperationException(method.getName());
            closed.set(true);
            return null;
        });
        var eventBus = proxy(EventBus.class, (object, method, args) -> {
            assertEquals("subscribe", method.getName());
            assertSame(plugin, args[0]);
            assertEquals(UserDataRecalculateEvent.class, args[1]);
            callback.set((Consumer<UserDataRecalculateEvent>) args[2]);
            return subscription;
        });

        var player = server.addPlayer("LuckPermsStaff");
        var permission = player.addAttachment(plugin);
        permission.setPermission(STAFF_ACCESS, true);
        assertTrue(plugin.staffPreferences().setLanguage(player, "en"));
        permission.setPermission(STAFF_ACCESS, false);
        var uuid = player.getUniqueId();
        var user = proxy(User.class, (object, method, args) -> {
            if (!method.getName().equals("getUniqueId")) throw new UnsupportedOperationException(method.getName());
            return uuid;
        });
        var event = proxy(UserDataRecalculateEvent.class, (object, method, args) -> {
            if (!method.getName().equals("getUser")) throw new UnsupportedOperationException(method.getName());
            return user;
        });
        var hook = new LuckPermsStaffReconciliation(plugin, eventBus);
        try {
            CompletableFuture.runAsync(() -> callback.get().accept(event)).join();
            assertTrue(Files.isRegularFile(file(player)));
            server.getScheduler().performOneTick();
            assertFalse(Files.exists(file(player)));
            assertEquals("es", plugin.lang().getPlayerLanguage(player));
        } finally {
            hook.shutdown();
        }
        assertTrue(closed.get());
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler));
    }

    private PlayerMock staff(String name) {
        var player = server.addPlayer(name);
        assign(player, STAFF);
        assertTrue(plugin.staffPreferences().setLanguage(player, "en"));
        assertTrue(Files.isRegularFile(file(player)));
        return player;
    }

    private void assign(PlayerMock player, String rank) {
        ranks.assignPlayerToRank(player.getUniqueId(), player.getName(), rank, null, null);
    }

    private Path file(PlayerMock player) {
        return plugin.getDataFolder().toPath().resolve("staff-preferences").resolve(player.getUniqueId() + ".yml");
    }
}
