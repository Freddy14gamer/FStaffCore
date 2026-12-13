package com.freddyold.fstaffcore.util;

import org.bukkit.entity.Player;
import org.junit.Test;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

/** Simula permisos que cambian mientras un menu espera una respuesta. */
public class StaffAuthorizationTest extends com.freddyold.fstaffcore.RegistryTestBase {
    private final Map<UUID, Player> sessions = new HashMap<>();
    private Player player(UUID uuid, Set<String> permissions, AtomicBoolean online) {
        var server = (org.bukkit.Server) Proxy.newProxyInstance(org.bukkit.Server.class.getClassLoader(), new Class<?>[]{org.bukkit.Server.class},
                (proxy, method, args) -> { if (method.getName().equals("getPlayer")) return sessions.get(args[0]); throw new UnsupportedOperationException(method.getName()); });
        Player actor = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (proxy, method, args) -> {
            return switch (method.getName()) {
                case "getUniqueId" -> uuid;
                case "getServer" -> server;
                case "isOnline" -> online.get();
                case "hasPermission" -> permissions.contains(args[0]);
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                case "toString" -> "TestPlayer";
                default -> throw new UnsupportedOperationException(method.getName());
            };
        });
        sessions.put(uuid, actor);
        return actor;
    }
    @Test public void permissionRemovalAndTraineeAreCheckedAtExecution() {
        var permissions = new HashSet<>(Set.of("fstaffmode.sanciones", "fstaffmode.logs"));
        var online = new AtomicBoolean(true); var actor = player(UUID.randomUUID(), permissions, online);
        assertTrue(StaffAuthorization.canExecute(actor, "fstaffmode.sanciones"));
        permissions.remove("fstaffmode.sanciones"); assertFalse(StaffAuthorization.canExecute(actor, "fstaffmode.sanciones"));
        permissions.add("fstaffmode.sanciones"); permissions.add("fstaffmode.trainee");
        assertFalse(StaffAuthorization.canExecute(actor, "fstaffmode.sanciones"));
        assertTrue(StaffAuthorization.canView(actor, "fstaffmode.logs"));
        online.set(false); assertFalse(StaffAuthorization.canView(actor, "fstaffmode.logs"));
    }
    @Test public void deferredInputRechecksPermissionBeforeRunning() {
        var permissions = new HashSet<>(Set.of("fstaffmode.ranks"));
        var actor = player(UUID.randomUUID(), permissions, new AtomicBoolean(true));
        var inputs = new ChatInputManager(); var changes = new AtomicInteger();
        inputs.requestAuthorized(actor, "fstaffmode.ranks", ignored -> changes.incrementAndGet());
        var captured = inputs.take(actor); permissions.clear(); captured.accept("admin");
        assertEquals(0, changes.get());
        permissions.add("fstaffmode.ranks");
        inputs.requestAuthorized(actor, "fstaffmode.ranks", ignored -> changes.incrementAndGet());
        assertTrue(inputs.handle(actor, "Helper")); assertEquals(1, changes.get());
    }
    @Test public void stalePlayerSessionCannotConsumeReconnectInput() {
        UUID uuid = UUID.randomUUID(); var oldOnline = new AtomicBoolean(true);
        var oldActor = player(uuid, Set.of(), oldOnline); var newActor = player(uuid, Set.of(), new AtomicBoolean(true));
        var inputs = new ChatInputManager(); var changes = new AtomicInteger();
        inputs.request(oldActor, ignored -> changes.incrementAndGet());
        var queued = inputs.take(oldActor); oldOnline.set(false); queued.accept("stale");
        assertEquals(0, changes.get());
        inputs.request(newActor, ignored -> changes.incrementAndGet());
        assertFalse(inputs.handle(oldActor, "stale")); assertTrue(inputs.isPending(newActor));
        assertTrue(inputs.handle(newActor, "current")); assertEquals(1, changes.get());
    }
    @Test public void aMessageIsBoundToOneInputRequest() {
        var actor = player(UUID.randomUUID(), Set.of(), new AtomicBoolean(true));
        var inputs = new ChatInputManager(); var first = new AtomicInteger(); var second = new AtomicInteger();
        inputs.request(actor, ignored -> { first.incrementAndGet(); inputs.request(actor, other -> second.incrementAndGet()); });
        var captured = inputs.take(actor); assertNull(inputs.take(actor)); captured.accept("first");
        assertEquals(1, first.get()); assertEquals(0, second.get());
        inputs.cancel(actor); assertFalse(inputs.handle(actor, "second"));
    }
    @Test public void reconnectedUuidDoesNotReactivateOldCapturedActor() {
        UUID uuid = UUID.randomUUID(); var permission = Set.of("fstaffmode.ranks");
        var oldActor = player(uuid, permission, new AtomicBoolean(true));
        var inputs = new ChatInputManager(); var writes = new AtomicInteger();
        inputs.requestAuthorized(oldActor, "fstaffmode.ranks", ignored -> writes.incrementAndGet());
        var captured = inputs.take(oldActor);
        var currentActor = player(uuid, permission, new AtomicBoolean(true));
        assertFalse(StaffAuthorization.canExecute(oldActor, "fstaffmode.ranks"));
        assertTrue(StaffAuthorization.canExecute(currentActor, "fstaffmode.ranks"));
        captured.accept("stale"); assertEquals(0, writes.get());
    }
    @Test public void cancellingAfterCaptureInvalidatesTheQueuedCallback() {
        var actor = player(UUID.randomUUID(), Set.of(), new AtomicBoolean(true));
        var inputs = new ChatInputManager(); var changes = new AtomicInteger();
        inputs.request(actor, ignored -> changes.incrementAndGet()); var queued = inputs.take(actor);
        assertFalse(inputs.isPending(actor)); inputs.cancel(actor); queued.accept("old");
        assertEquals(0, changes.get());
    }
    @Test public void aNewRequestInvalidatesAnAlreadyQueuedAnswer() {
        var actor = player(UUID.randomUUID(), Set.of(), new AtomicBoolean(true));
        var inputs = new ChatInputManager(); var old = new AtomicInteger(); var current = new AtomicInteger();
        inputs.request(actor, ignored -> old.incrementAndGet()); var queued = inputs.take(actor);
        inputs.request(actor, ignored -> current.incrementAndGet()); queued.accept("old");
        assertEquals(0, old.get()); assertTrue(inputs.isPending(actor));
        assertTrue(inputs.handle(actor, "current")); assertEquals(1, current.get());
    }
    @Test public void capturedCallbacksCannotExecuteTwice() {
        var actor = player(UUID.randomUUID(), Set.of(), new AtomicBoolean(true));
        var inputs = new ChatInputManager(); var changes = new AtomicInteger();
        inputs.request(actor, ignored -> changes.incrementAndGet()); var queued = inputs.take(actor);
        queued.accept("first"); queued.accept("again"); assertEquals(1, changes.get());
    }
}
