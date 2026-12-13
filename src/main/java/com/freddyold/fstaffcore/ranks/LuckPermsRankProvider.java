package com.freddyold.fstaffcore.ranks;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.node.types.InheritanceNode;
import net.luckperms.api.node.types.PermissionNode;
import net.luckperms.api.node.types.PrefixNode;
import net.luckperms.api.node.types.WeightNode;
import net.luckperms.api.node.Node;
import org.bukkit.entity.Player;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Carga datos fuera del hilo principal y autoriza justo antes de cambiar los nodos. */
public class LuckPermsRankProvider implements RankProvider {
    private final RankTasks tasks;
    private final LuckPerms luckPerms;
    private final Map<UUID, String> playerRankCache;
    private final CompletableFuture<Void> ready;
    private final Player actor;

    public LuckPermsRankProvider(FStaffCore plugin) {
        this(LuckPermsProvider.get(), RankTasks.bukkit(plugin), new ConcurrentHashMap<>(), CompletableFuture.completedFuture(null), null);
    }

    LuckPermsRankProvider(LuckPerms luckPerms, RankTasks tasks, Player actor) {
        this(luckPerms, tasks, new ConcurrentHashMap<>(), CompletableFuture.completedFuture(null), actor);
    }

    private LuckPermsRankProvider(LuckPerms luckPerms, RankTasks tasks,
                                   Map<UUID, String> playerRanks, CompletableFuture<Void> ready, Player actor) {
        this.tasks = tasks; this.luckPerms = luckPerms;
        this.playerRankCache = playerRanks; this.ready = ready; this.actor = actor;
    }

    @Override public RankProvider forActor(Player actor) {
        return new LuckPermsRankProvider(luckPerms, tasks, playerRankCache, ready, actor);
    }
    @Override public void whenReady(Runnable action) { ready.thenRun(() -> main(action)); }
    @Override public String providerName() { return "LuckPerms"; }

    private String key(String name) { return name.toLowerCase(java.util.Locale.ROOT); }
    private static boolean global(Node node) { return !node.hasExpiry() && node.getContexts().isEmpty(); }
    private String readPrefix(Group group) {
        return group.getNodes().stream().filter(node -> node instanceof PrefixNode && global(node))
                .map(node -> (PrefixNode) node).max(java.util.Comparator.comparingInt(PrefixNode::getPriority)).map(PrefixNode::getMetaValue).orElse("");
    }
    private int readWeight(Group group) {
        return group.getNodes().stream().filter(node -> node instanceof WeightNode && global(node))
                .mapToInt(node -> ((WeightNode) node).getWeight()).max().orElse(0);
    }

    @Override public void createRank(String name, Runnable done) {
        commit(() -> persisted(luckPerms.getGroupManager().createAndLoadGroup(key(name)), () -> { }, done));
    }
    @Override public void createRank(String name, Runnable done, java.util.function.Consumer<Throwable> failed) {
        main(() -> {
            if (actor != null && !StaffAuthorization.canExecute(actor, "fstaffmode.ranks")) {
                tasks.denied(actor);
                failed.accept(new IllegalStateException("El staff ya no puede crear rangos."));
                return;
            }
            try {
                luckPerms.getGroupManager().createAndLoadGroup(key(name)).whenComplete((group, error) -> main(() -> {
                    if (error != null) { failed.accept(error); return; }
                    if (group == null) { failed.accept(new IllegalStateException("LuckPerms no devolvio el rango creado.")); return; }
                    // La confirmacion llega despues de guardar y cargar el grupo, nunca antes.
                    if (done != null) done.run();
                }));
            } catch (RuntimeException error) { failed.accept(error); }
        });
    }
    @Override public void deleteRank(String name, Runnable done) {
        commit(() -> {
            Group group = luckPerms.getGroupManager().getGroup(key(name));
            if (group == null) return;
            persisted(luckPerms.getGroupManager().deleteGroup(group), () -> { }, done);
        });
    }
    @Override public void setPrefix(String name, String prefix, Runnable done) {
        editGroup(name, group -> {
            group.getNodes().stream().filter(node -> node instanceof PrefixNode && global(node)).toList().forEach(node -> group.data().remove(node));
            group.data().add(PrefixNode.builder(prefix, 100).build());
        }, done);
    }
    @Override public void setWeight(String name, int weight, Runnable done) {
        editGroup(name, group -> {
            group.getNodes().stream().filter(node -> node instanceof WeightNode && global(node)).toList().forEach(node -> group.data().remove(node));
            group.data().add(WeightNode.builder(weight).build());
        }, done);
    }
    @Override public void addPermission(String name, String permission, Runnable done) {
        editGroup(name, group -> {
            removeGlobalPermission(group, permission);
            group.data().add(PermissionNode.builder(permission).build());
        }, done);
    }
    @Override public void removePermission(String name, String permission, Runnable done) {
        editGroup(name, group -> removeGlobalPermission(group, permission), done);
    }
    private void removeGlobalPermission(Group group, String permission) {
        group.getNodes().stream().filter(node -> node instanceof PermissionNode value && global(node) && value.getPermission().equals(permission))
                .toList().forEach(node -> group.data().remove(node));
    }
    private void editGroup(String name, java.util.function.Consumer<Group> mutation, Runnable done) {
        commit(() -> {
            Group group = luckPerms.getGroupManager().getGroup(key(name));
            if (group == null) return;
            mutation.accept(group);
            persisted(luckPerms.getGroupManager().saveGroup(group), () -> { }, done);
        });
    }
    @Override public List<String> listRankNames() {
        return luckPerms.getGroupManager().getLoadedGroups().stream().map(group -> key(group.getName())).sorted().toList();
    }
    @Override public List<String> getRankPermissions(String name) {
        Group group = luckPerms.getGroupManager().getGroup(key(name));
        return group == null ? List.of() : group.getNodes().stream().filter(node -> node instanceof PermissionNode && node.getValue() && global(node))
                .map(node -> ((PermissionNode) node).getPermission()).distinct().sorted().toList();
    }
    @Override public String getRankPrefix(String name) {
        Group group = luckPerms.getGroupManager().getGroup(key(name)); return group == null ? "" : readPrefix(group);
    }
    @Override public int getRankWeight(String name) {
        Group group = luckPerms.getGroupManager().getGroup(key(name)); return group == null ? 0 : readWeight(group);
    }
    @Override public String getPlayerRank(UUID uuid) { return playerRankCache.get(uuid); }

    @Override public void assignPlayerToRank(UUID uuid, String name, String rank, Long duration, Runnable done) {
        luckPerms.getUserManager().loadUser(uuid).whenComplete((user, error) -> {
            if (error != null) { failure(error); return; }
            commit(() -> {
                var node = luckPerms.getNodeBuilderRegistry().forInheritance().group(key(rank));
                if (duration != null) node.expiry(Duration.ofMillis(duration));
                user.data().add(node.build());
                persisted(luckPerms.getUserManager().saveUser(user), () -> playerRankCache.put(uuid, key(rank)), done);
            });
        });
    }
    @Override public void assignPlayerPermission(UUID uuid, String name, String permission, Long duration, Runnable done) {
        luckPerms.getUserManager().loadUser(uuid).whenComplete((user, error) -> {
            if (error != null) { failure(error); return; }
            commit(() -> {
                var node = luckPerms.getNodeBuilderRegistry().forPermission().permission(permission);
                if (duration != null) node.expiry(Duration.ofMillis(duration));
                user.data().add(node.build());
                persisted(luckPerms.getUserManager().saveUser(user), () -> { }, done);
            });
        });
    }

    private void commit(Runnable mutation) {
        main(() -> {
            if (actor != null && !StaffAuthorization.canExecute(actor, "fstaffmode.ranks")) {
                tasks.denied(actor);
                return;
            }
            mutation.run();
        });
    }
    private void persisted(CompletableFuture<?> operation, Runnable updateCache, Runnable done) {
        operation.whenComplete((ignored, error) -> {
            if (error != null) { failure(error); return; }
            main(() -> {
                updateCache.run();
                // La auditoria debe completarse aunque el staff ya haya cerrado el menu.
                if (done != null) done.run();
            });
        });
    }
    private void main(Runnable action) {
        tasks.main(action);
    }
    private void failure(Throwable error) {
        tasks.failure(error);
    }
}
