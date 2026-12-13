package com.freddyold.fstaffcore.supervision;

import com.freddyold.fstaffcore.FStaffCore;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lets a staff member silently follow another staff member's key actions
 * (freeze, sanctions, vanish, entering/leaving staff mode) without the
 * watched staff knowing. The managers for those actions call notify()
 * right alongside their existing storage().logAction() call - watch mode
 * doesn't duplicate what counts as a notable action, it just listens in.
 */
public class WatchManager {

    private final FStaffCore plugin;
    private final Map<UUID, Set<UUID>> watchersByTarget = new ConcurrentHashMap<>();
    private final MiniMessage mm = MiniMessage.miniMessage();

    public WatchManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    /** Returns true if the watcher is now watching, false if they just stopped. */
    public boolean toggle(Player watcher, Player target) {
        Set<UUID> watchers = watchersByTarget.computeIfAbsent(target.getUniqueId(), id -> ConcurrentHashMap.newKeySet());
        if (watchers.remove(watcher.getUniqueId())) {
            return false;
        }
        watchers.add(watcher.getUniqueId());
        return true;
    }

    public void notify(UUID actorUuid, String description) {
        Set<UUID> watchers = watchersByTarget.get(actorUuid);
        if (watchers == null || watchers.isEmpty()) {
            return;
        }
        Player actor = plugin.getServer().getPlayer(actorUuid);
        String actorName = actor != null ? actor.getName() : "?";
        var component = mm.deserialize("<dark_gray>[Watch] <gray>" + actorName + " " + description + "</gray>");
        for (UUID watcherId : watchers) {
            Player watcher = plugin.getServer().getPlayer(watcherId);
            if (watcher != null) {
                watcher.sendMessage(component);
            }
        }
    }

    public void clearOnQuit(Player player) {
        watchersByTarget.remove(player.getUniqueId());
        watchersByTarget.values().forEach(set -> set.remove(player.getUniqueId()));
    }
}
