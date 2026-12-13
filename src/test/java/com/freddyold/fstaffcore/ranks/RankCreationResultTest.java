package com.freddyold.fstaffcore.ranks;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.group.GroupManager;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.junit.Test;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

/** Comprueba los dos finales de una creacion sin simular un servidor completo. */
public class RankCreationResultTest extends com.freddyold.fstaffcore.RegistryTestBase {
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static final class Fixture {
        final ArrayDeque<Runnable> queue = new ArrayDeque<>();
        final CompletableFuture<Group> creating = new CompletableFuture<>();
        final AtomicInteger starts = new AtomicInteger(), done = new AtomicInteger(), failed = new AtomicInteger(), denied = new AtomicInteger();
        final AtomicReference<Player> current = new AtomicReference<>();
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Set<String> permissions = new HashSet<>(Set.of("fstaffmode.ranks"));
        final Player actor;
        final Group group;
        final LuckPermsRankProvider provider;
        boolean online = true, loaded, throwOnStart;
        Fixture() {
            UUID uuid = UUID.randomUUID();
            Server server = proxy(Server.class, (object, method, args) -> {
                if (method.getName().equals("getPlayer")) return current.get();
                throw new UnsupportedOperationException(method.getName());
            });
            actor = proxy(Player.class, (object, method, args) -> switch (method.getName()) {
                case "getUniqueId" -> uuid;
                case "getServer" -> server;
                case "isOnline" -> online;
                case "hasPermission" -> permissions.contains(args[0]);
                default -> throw new UnsupportedOperationException(method.getName());
            });
            current.set(actor);
            group = proxy(Group.class, (object, method, args) -> switch (method.getName()) {
                case "getName" -> "helper";
                case "hashCode" -> System.identityHashCode(object);
                case "equals" -> object == args[0];
                default -> throw new UnsupportedOperationException(method.getName());
            });
            GroupManager groups = proxy(GroupManager.class, (object, method, args) -> switch (method.getName()) {
                case "createAndLoadGroup" -> {
                    starts.incrementAndGet(); assertEquals("helper", args[0]);
                    if (throwOnStart) throw new IllegalStateException("No se pudo iniciar.");
                    yield creating;
                }
                case "getLoadedGroups" -> loaded ? Set.of(group) : Set.of();
                default -> throw new UnsupportedOperationException(method.getName());
            });
            LuckPerms api = proxy(LuckPerms.class, (object, method, args) -> {
                if (method.getName().equals("getGroupManager")) return groups;
                throw new UnsupportedOperationException(method.getName());
            });
            RankTasks tasks = new RankTasks() {
                public void main(Runnable action) { queue.add(action); }
                public void async(Runnable action) { queue.add(action); }
                public void failure(Throwable error) { throw new AssertionError(error); }
                public void denied(Player actor) { denied.incrementAndGet(); }
            };
            provider = new LuckPermsRankProvider(api, tasks, actor);
        }
        void start() {
            provider.createRank("HELPER", () -> { assertTrue(provider.listRankNames().contains("helper")); done.incrementAndGet(); },
                    error -> { failed.incrementAndGet(); failure.set(error); });
        }
        void drain() { while (!queue.isEmpty()) queue.remove().run(); }
        void succeed() { loaded = true; creating.complete(group); drain(); }
    }

    @Test public void successWaitsUntilTheSavedGroupIsAvailable() {
        var f = new Fixture(); f.start(); assertEquals(0, f.starts.get());
        f.drain(); assertEquals(1, f.starts.get()); assertEquals(0, f.done.get());
        f.succeed(); assertEquals(1, f.done.get()); assertEquals(0, f.failed.get());
    }

    @Test public void rejectedPersistenceUnblocksTheMenuWithoutReportingSuccess() {
        var f = new Fixture(); f.start(); f.drain();
        var error = new IllegalStateException("No se pudo guardar."); f.creating.completeExceptionally(error); f.drain();
        assertEquals(0, f.done.get()); assertEquals(1, f.failed.get()); assertSame(error, f.failure.get());
    }

    @Test public void synchronousProviderFailureHasTheSameTerminalResult() {
        var f = new Fixture(); f.throwOnStart = true; f.start(); f.drain();
        assertEquals(0, f.done.get()); assertEquals(1, f.failed.get());
    }

    @Test public void aMissingGroupIsNotPresentedAsCreated() {
        var f = new Fixture(); f.start(); f.drain(); f.creating.complete(null); f.drain();
        assertEquals(0, f.done.get()); assertEquals(1, f.failed.get());
    }

    @Test public void revocationBeforeTheQueuedStartPreventsCreation() {
        var f = new Fixture(); f.start(); f.permissions.clear(); f.drain();
        assertEquals(0, f.starts.get()); assertEquals(0, f.done.get()); assertEquals(1, f.failed.get()); assertEquals(1, f.denied.get());
    }

    @Test public void traineeBeforeTheQueuedStartPreventsCreation() {
        var f = new Fixture(); f.start(); f.permissions.add("fstaffmode.trainee"); f.drain();
        assertEquals(0, f.starts.get()); assertEquals(1, f.failed.get());
    }

    @Test public void aReconnectCannotReuseTheOriginalCreationRequest() {
        var f = new Fixture(); f.start(); f.current.set(proxy(Player.class, (object, method, args) -> null)); f.drain();
        assertEquals(0, f.starts.get()); assertEquals(1, f.failed.get());
    }

    @Test public void successfulPersistenceStillNotifiesTheAuditAfterLeaving() {
        var f = new Fixture(); f.start(); f.drain(); f.online = false; f.permissions.clear(); f.succeed();
        assertEquals(1, f.done.get()); assertEquals(0, f.failed.get());
    }
}
