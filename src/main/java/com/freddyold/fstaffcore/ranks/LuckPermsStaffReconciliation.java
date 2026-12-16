package com.freddyold.fstaffcore.ranks;

import com.freddyold.fstaffcore.FStaffCore;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.event.EventBus;
import net.luckperms.api.event.EventSubscription;
import net.luckperms.api.event.user.UserDataRecalculateEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** The optional permission provider can signal from any thread; Bukkit stays on the main thread. */
final class LuckPermsStaffReconciliation {
    private final Set<UUID> pending = ConcurrentHashMap.newKeySet();
    private final EventSubscription<UserDataRecalculateEvent> subscription;
    private final BukkitTask task;

    LuckPermsStaffReconciliation(FStaffCore plugin) {
        this(plugin, LuckPermsProvider.get().getEventBus());
    }

    LuckPermsStaffReconciliation(FStaffCore plugin, EventBus events) {
        subscription = events.subscribe(plugin, UserDataRecalculateEvent.class,
                event -> pending.add(event.getUser().getUniqueId()));
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            var preferences = plugin.staffPreferences();
            if (preferences == null || plugin.isShuttingDown()) return;
            for (UUID id : pending) {
                if (!pending.remove(id)) continue;
                var player = plugin.getServer().getPlayer(id);
                if (player != null) preferences.reconcile(player);
                // There is no reliable platform permission view for a user who is offline.
            }
        }, 1L, 5L);
    }

    void shutdown() {
        subscription.close();
        task.cancel();
        pending.clear();
    }
}
