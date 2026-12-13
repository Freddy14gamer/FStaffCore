package com.freddyold.fstaffcore.ranks;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import net.luckperms.api.model.user.UserManager;
import net.luckperms.api.model.data.NodeMap;
import net.luckperms.api.model.data.DataMutateResult;
import net.luckperms.api.node.NodeBuilderRegistry;
import net.luckperms.api.node.types.InheritanceNode;
import net.luckperms.api.node.types.PermissionNode;
import org.bukkit.entity.Player;
import org.junit.Test;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

/** Retrasa la carga de LuckPerms y cambia permisos antes de completar la espera. */
public class RankAuthorizationTest extends com.freddyold.fstaffcore.RegistryTestBase {
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }
    private static final class Queue implements RankTasks {
        final ArrayDeque<Runnable> pending = new ArrayDeque<>();
        int denied;
        public void main(Runnable action) { pending.add(action); }
        public void async(Runnable action) { pending.add(action); }
        public void failure(Throwable error) { throw new AssertionError(error); }
        public void denied(Player actor) { denied++; }
        void drain() { while (!pending.isEmpty()) pending.remove().run(); }
    }
    private static final class Fixture {
        final Set<String> permissions = new HashSet<>(Set.of("fstaffmode.ranks"));
        boolean online = true;
        final Queue queue = new Queue();
        final CompletableFuture<User> loading = new CompletableFuture<>();
        final CompletableFuture<Void> saving = new CompletableFuture<>();
        boolean delayedSave;
        final AtomicInteger adds = new AtomicInteger(), saves = new AtomicInteger(), done = new AtomicInteger();
        final Player actor;
        final java.util.concurrent.atomic.AtomicReference<Player> current = new java.util.concurrent.atomic.AtomicReference<>();
        final User user;
        final LuckPermsRankProvider provider;
        Fixture() {
            UUID actorUuid = UUID.randomUUID();
            var server = proxy(org.bukkit.Server.class, (object, method, args) -> {
                if (method.getName().equals("getPlayer")) return current.get();
                throw new UnsupportedOperationException(method.getName());
            });
            actor = proxy(Player.class, (object, method, args) -> switch (method.getName()) {
                case "getUniqueId" -> actorUuid;
                case "getServer" -> server;
                case "isOnline" -> online;
                case "hasPermission" -> permissions.contains(args[0]);
                default -> throw new UnsupportedOperationException(method.getName());
            });
            current.set(actor);
            NodeMap nodes = proxy(NodeMap.class, (object, method, args) -> {
                if (method.getName().equals("add")) { adds.incrementAndGet(); return DataMutateResult.SUCCESS; }
                throw new UnsupportedOperationException(method.getName());
            });
            user = proxy(User.class, (object, method, args) -> {
                if (method.getName().equals("data")) return nodes;
                throw new UnsupportedOperationException(method.getName());
            });
            UserManager users = proxy(UserManager.class, (object, method, args) -> switch (method.getName()) {
                case "loadUser" -> loading;
                case "saveUser" -> { saves.incrementAndGet(); yield delayedSave ? saving : CompletableFuture.completedFuture(null); }
                default -> throw new UnsupportedOperationException(method.getName());
            });
            var inheritance = proxy(InheritanceNode.Builder.class, (object, method, args) ->
                    method.getName().equals("build") ? proxy(InheritanceNode.class, (o, m, a) -> null) : object);
            var permission = proxy(PermissionNode.Builder.class, (object, method, args) ->
                    method.getName().equals("build") ? proxy(PermissionNode.class, (o, m, a) -> null) : object);
            var builders = proxy(NodeBuilderRegistry.class, (object, method, args) -> switch (method.getName()) {
                case "forInheritance" -> inheritance;
                case "forPermission" -> permission;
                default -> throw new UnsupportedOperationException(method.getName());
            });
            LuckPerms api = proxy(LuckPerms.class, (object, method, args) -> switch (method.getName()) {
                case "getUserManager" -> users;
                case "getNodeBuilderRegistry" -> builders;
                default -> throw new UnsupportedOperationException(method.getName());
            });
            provider = new LuckPermsRankProvider(api, queue, actor);
        }
        void start(boolean permission) {
            if (permission) provider.assignPlayerPermission(UUID.randomUUID(), "Target", "fstaffmode.use", null, done::incrementAndGet);
            else provider.assignPlayerToRank(UUID.randomUUID(), "Target", "Helper", null, done::incrementAndGet);
        }
        void finish() { loading.complete(user); queue.drain(); }
    }

    @Test public void revokedPermissionDuringLoadCannotAssignRank() {
        var f = new Fixture(); f.start(false); f.permissions.clear(); f.finish();
        assertEquals(0, f.adds.get()); assertEquals(0, f.saves.get()); assertEquals(0, f.done.get()); assertEquals(1, f.queue.denied);
    }
    @Test public void traineeDuringLoadCannotAssignIndividualPermission() {
        var f = new Fixture(); f.start(true); f.permissions.add("fstaffmode.trainee"); f.finish();
        assertEquals(0, f.adds.get()); assertEquals(0, f.saves.get());
    }
    @Test public void disconnectedActorCannotCommitLoadedAssignment() {
        var f = new Fixture(); f.start(false); f.online = false; f.finish();
        assertEquals(0, f.adds.get()); assertEquals(0, f.saves.get());
    }
    @Test public void aReconnectCannotReuseTheOldLoadedActor() {
        var f = new Fixture(); f.start(false);
        f.current.set(proxy(Player.class, (object, method, args) -> null)); f.finish();
        assertEquals(0, f.adds.get()); assertEquals(0, f.saves.get());
    }
    @Test public void validActorCanStillAssignRankAndReceiveCompletion() {
        var f = new Fixture(); f.start(false); f.finish();
        assertEquals(1, f.adds.get()); assertEquals(1, f.saves.get()); assertEquals(1, f.done.get());
    }
    @Test public void validActorCanStillAssignIndividualPermission() {
        var f = new Fixture(); f.start(true); f.finish();
        assertEquals(1, f.adds.get()); assertEquals(1, f.saves.get()); assertEquals(1, f.done.get());
    }
    @Test public void completedPersistenceStillNotifiesTheAuditAfterPermissionLoss() {
        var f = new Fixture(); f.delayedSave = true; f.start(true); f.finish();
        assertEquals(1, f.saves.get()); assertEquals(0, f.done.get());
        f.permissions.clear(); f.online = false; f.saving.complete(null); f.queue.drain();
        assertEquals(1, f.done.get());
    }
    @Test public void standaloneActorViewBlocksAllWritesButKeepsReadsAvailable() {
        var f = new Fixture(); var writes = new AtomicInteger();
        RankProvider delegate = proxy(RankProvider.class, (object, method, args) -> {
            if (method.getName().equals("listRankNames")) return List.of("Helper");
            writes.incrementAndGet(); return null;
        });
        RankProvider guarded = new AuthorizedRankProvider(delegate, f.actor);
        f.permissions.add("fstaffmode.trainee");
        guarded.createRank("x", null); guarded.deleteRank("x", null); guarded.setPrefix("x", "prefix", null);
        guarded.setWeight("x", 1, null); guarded.addPermission("x", "p", null); guarded.removePermission("x", "p", null);
        guarded.assignPlayerToRank(UUID.randomUUID(), "Target", "Helper", null, null);
        guarded.assignPlayerPermission(UUID.randomUUID(), "Target", "p", null, null);
        assertEquals(0, writes.get()); assertEquals(List.of("Helper"), guarded.listRankNames());
        f.permissions.remove("fstaffmode.trainee"); guarded.assignPlayerToRank(UUID.randomUUID(), "Target", "Helper", null, null);
        assertEquals(1, writes.get());
    }
}
