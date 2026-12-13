package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.RegistryTestBase;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.*;
import static org.junit.Assert.*;

public class GenericPlayerSelectorTest extends RegistryTestBase {
    private final Map<UUID, Player> online = new HashMap<>();
    private final Set<UUID> hidden = new HashSet<>();
    private final Set<UUID> staff = new HashSet<>();

    private Player add(String name) {
        UUID id = UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var server = (Server) Proxy.newProxyInstance(Server.class.getClassLoader(), new Class<?>[]{Server.class},
                (proxy, method, args) -> online.get(args[0]));
        var player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (proxy,method,args) -> switch (method.getName()) {
                    case "getServer" -> server;
                    case "getName" -> name;
                    case "getUniqueId" -> id;
                    case "isOnline" -> true;
                    case "canSee" -> !hidden.contains(((Player)args[0]).getUniqueId());
                    case "hasPermission" -> "fstaffmode.use".equals(args[0]) && staff.contains(id);
                    case "hashCode" -> id.hashCode();
                    case "equals" -> proxy == args[0];
                    case "toString" -> name;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        online.put(id, player);
        return player;
    }

    @Test public void oldSessionsHiddenAndSelfCannotBeSelected() {
        var viewer = add("Viewer");
        var other = add("Other");
        assertTrue(GenericPlayerSelector.visible(viewer, other));
        assertFalse(GenericPlayerSelector.visible(viewer, viewer));
        hidden.add(other.getUniqueId());
        assertFalse(GenericPlayerSelector.visible(viewer, other));
        hidden.clear();
        var reconnected = add("Other");
        assertFalse(GenericPlayerSelector.visible(viewer, other));
        assertTrue(GenericPlayerSelector.visible(viewer, reconnected));
        add("Viewer");
        assertFalse(GenericPlayerSelector.visible(viewer, reconnected));
    }

    @Test public void authorizationFollowsAccessModeAndViewerSession() {
        var v = add("Viewer");
        var restricted = new GenericPlayerSelectorHolder(v,p->{},null,List.of(),"",0);
        var publicView = new GenericPlayerSelectorHolder(v,p->{},null,List.of(),"",0,true);
        assertTrue(GenericPlayerSelector.allowed(publicView));
        assertFalse(GenericPlayerSelector.allowed(restricted));
        staff.add(v.getUniqueId());
        assertTrue(GenericPlayerSelector.allowed(restricted));
        staff.clear();
        assertFalse(GenericPlayerSelector.allowed(restricted));
        add("Viewer");
        assertFalse(GenericPlayerSelector.allowed(publicView));
    }

    @Test public void pageKeepsOriginalSessionUntilExplicitRefresh() {
        var v = add("Viewer");
        var list = new ArrayList<Player>();
        for (int i = 0; i < 29; i++) list.add(add("user" + i));
        var holder = new GenericPlayerSelectorHolder(v,p->{},null,list,"",1);
        Player displayed = list.get(28);
        list.set(28,add("user28"));
        assertSame(displayed,holder.at(10));
        assertFalse(GenericPlayerSelector.visible(v,holder.at(10)));
        assertNull(holder.at(11));
        assertNull(holder.at(0));
        assertNull(holder.at(49));
        holder.setCandidates(list);
        assertSame(list.get(28),holder.at(10));
    }

    @Test public void orderAndSearchIgnoreCaseAndTreatPatternsLiterally() {
        var data = List.of(add("bEE"),add("Alba"),add("zeta"));
        assertEquals("Alba",data.stream().sorted(GenericPlayerSelector.order(false)).findFirst().get().getName());
        assertEquals("zeta",data.stream().sorted(GenericPlayerSelector.order(true)).findFirst().get().getName());
        assertTrue(GenericPlayerSelector.matches("Freddyold"," DYol "));
        assertFalse(GenericPlayerSelector.matches("Fred","F.*d"));
        assertTrue(GenericPlayerSelector.matches(".Fred","."));
    }
}
