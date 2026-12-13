package com.freddyold.fstaffcore.ranks;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.context.ImmutableContextSet;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.group.GroupManager;
import net.luckperms.api.model.data.NodeMap;
import net.luckperms.api.model.data.DataMutateResult;
import net.luckperms.api.node.Node;
import net.luckperms.api.node.types.PermissionNode;
import net.luckperms.api.node.types.PrefixNode;
import net.luckperms.api.node.types.WeightNode;
import org.bukkit.entity.Player;
import org.junit.Test;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static org.junit.Assert.*;

/** El editor no confunde permisos globales con reglas temporales o de otros contextos. */
public class LuckPermsRankViewTest {
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }
    private Node node(Class<? extends Node> type, String value, int number, boolean enabled, boolean temporary, boolean contextual) {
        var contexts = proxy(ImmutableContextSet.class, (object, method, args) -> {
            if (method.getName().equals("isEmpty")) return !contextual; throw new UnsupportedOperationException(method.getName());
        });
        return proxy(type, (object, method, args) -> switch (method.getName()) {
            case "getPermission", "getMetaValue" -> value;
            case "getPriority", "getWeight" -> number;
            case "getValue" -> enabled;
            case "hasExpiry" -> temporary;
            case "getContexts" -> contexts;
            case "equals" -> object == args[0];
            case "hashCode" -> System.identityHashCode(object);
            default -> throw new UnsupportedOperationException(method.getName());
        });
    }
    private static final class Fixture {
        final List<Node> nodes = new ArrayList<>(); boolean loaded = true;
        int saves;
        final LuckPermsRankProvider provider;
        Fixture() {
            var data = proxy(NodeMap.class, (object, method, args) -> {
                if (method.getName().equals("remove")) { nodes.remove(args[0]); return DataMutateResult.SUCCESS; }
                throw new UnsupportedOperationException(method.getName());
            });
            var group = proxy(Group.class, (object, method, args) -> switch (method.getName()) {
                case "getName" -> "mod";
                case "getNodes" -> nodes;
                case "data" -> data;
                case "hashCode" -> System.identityHashCode(object);
                case "equals" -> object == args[0];
                default -> throw new UnsupportedOperationException(method.getName());
            });
            var groups = proxy(GroupManager.class, (object, method, args) -> switch (method.getName()) {
                case "getGroup" -> loaded ? group : null;
                case "getLoadedGroups" -> loaded ? Set.of(group) : Set.of();
                case "saveGroup" -> { saves++; yield CompletableFuture.completedFuture(null); }
                default -> throw new UnsupportedOperationException(method.getName());
            });
            var api = proxy(LuckPerms.class, (object, method, args) -> {
                if (method.getName().equals("getGroupManager")) return groups; throw new UnsupportedOperationException(method.getName());
            });
            var tasks = new RankTasks() {
                public void main(Runnable action) { action.run(); }
                public void async(Runnable action) { action.run(); }
                public void denied(Player actor) { fail(); }
                public void failure(Throwable error) { throw new AssertionError(error); }
            };
            provider = new LuckPermsRankProvider(api, tasks, null);
        }
    }
    @Test public void onlyPositiveGlobalPermanentPermissionsAreShown() {
        var f = new Fixture();
        f.nodes.add(node(PermissionNode.class, "plugin.allowed", 0, true, false, false));
        f.nodes.add(node(PermissionNode.class, "plugin.denied", 0, false, false, false));
        f.nodes.add(node(PermissionNode.class, "plugin.temporary", 0, true, true, false));
        f.nodes.add(node(PermissionNode.class, "plugin.world", 0, true, false, true));
        assertEquals(List.of("plugin.allowed"), f.provider.getRankPermissions("mod"));
    }
    @Test public void togglingOffDoesNotRemoveScopedOrTemporaryCopiesOfTheSameNode() {
        var f = new Fixture(); var global = node(PermissionNode.class, "plugin.use", 0, true, false, false);
        var contextual = node(PermissionNode.class, "plugin.use", 0, true, false, true);
        var temporary = node(PermissionNode.class, "plugin.use", 0, true, true, false);
        f.nodes.addAll(List.of(global, contextual, temporary)); f.provider.removePermission("mod", "plugin.use", null);
        assertEquals(List.of(contextual, temporary), f.nodes); assertEquals(1, f.saves);
    }
    @Test public void externalNodeChangesAreVisibleWithoutAnObsoletePluginCache() {
        var f = new Fixture(); f.nodes.add(node(PermissionNode.class, "plugin.before", 0, true, false, false));
        assertEquals(List.of("plugin.before"), f.provider.getRankPermissions("mod"));
        f.nodes.clear(); f.nodes.add(node(PermissionNode.class, "plugin.after", 0, true, false, false));
        assertEquals(List.of("plugin.after"), f.provider.getRankPermissions("mod"));
    }
    @Test public void deletingOrUnloadingAGroupDoesNotLeaveAFalseEditableRank() {
        var f = new Fixture(); assertEquals(List.of("mod"), f.provider.listRankNames()); f.loaded = false;
        assertTrue(f.provider.listRankNames().isEmpty()); assertTrue(f.provider.getRankPermissions("mod").isEmpty());
    }
    @Test public void globalPrefixPriorityAndWeightIgnoreOtherContexts() {
        var f = new Fixture();
        f.nodes.add(node(PrefixNode.class, "Low", 10, true, false, false));
        f.nodes.add(node(PrefixNode.class, "High", 100, true, false, false));
        f.nodes.add(node(PrefixNode.class, "World", 500, true, false, true));
        f.nodes.add(node(WeightNode.class, "", 20, true, false, false));
        f.nodes.add(node(WeightNode.class, "", 999, true, false, true));
        assertEquals("High", f.provider.getRankPrefix("mod")); assertEquals(20, f.provider.getRankWeight("mod"));
    }
}
