package com.freddyold.fstaffcore.investigation;

import org.bukkit.entity.Player;
import org.junit.Test;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.UUID;
import static org.junit.Assert.*;

/** Una salida no debe dejar revisiones que nadie pueda atender. */
public class InvestigationCleanupTest extends com.freddyold.fstaffcore.RegistryTestBase {
    @Test public void leavingStaffReleasesTheirTargetsAndKeepsOtherInvestigators() throws Exception {
        var manager = new InvestigationManager(null);
        var field = InvestigationManager.class.getDeclaredField("investigating"); field.setAccessible(true);
        @SuppressWarnings("unchecked") var entries = (Map<UUID, UUID>) field.get(manager);
        UUID leaving = UUID.randomUUID(), other = UUID.randomUUID(), target = UUID.randomUUID(), preserved = UUID.randomUUID();
        entries.put(target, leaving); entries.put(leaving, other); entries.put(preserved, other);
        Player player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (object, method, args) -> { if (method.getName().equals("getUniqueId")) return leaving; throw new UnsupportedOperationException(); });
        manager.clearOnQuit(player);
        assertEquals(Map.of(preserved, other), entries); assertEquals(1, manager.count());
        manager.clearOnQuit(player); assertEquals(1, manager.count());
    }
}
