package com.freddyold.fstaffcore.listeners;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Auto-deactivates staff mode on disconnect (the bug we saw in Staff+ where
 * reconnecting kept a stale staff-mode state), re-syncs vanish visibility
 * for newly joined players, and re-applies vanish hiding after a teleport
 * or world change - Bukkit's hidePlayer state can get silently reset when
 * a player crosses a world/chunk boundary via teleport, which staff do
 * constantly (random tp, investigate, leaving staff mode).
 */
public class PlayerConnectionListener implements Listener {

    private final FStaffCore plugin;

    public PlayerConnectionListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.vanish().applyVisibilityFor(event.getPlayer());
        plugin.ranks().onPlayerJoin(event.getPlayer());
        plugin.staffPreferences().onJoin(event.getPlayer());
        plugin.staffIndicator().initializePlayer(event.getPlayer());
        plugin.staffIndicator().refreshEveryone();
        plugin.staffMode().resumeIfNeeded(event.getPlayer());
        plugin.freeze().resumeOnJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.chatInput().cancel(event.getPlayer());
        plugin.sanctions().discardDraft(event.getPlayer());
        plugin.freeze().handleDisconnect(event.getPlayer());
        plugin.staffMode().handleDisconnect(event.getPlayer());
        plugin.vanish().clearOnQuit(event.getPlayer());
        plugin.investigation().clearOnQuit(event.getPlayer());
        plugin.staffPreferences().onQuit(event.getPlayer());
        plugin.ranks().onPlayerQuit(event.getPlayer());
        plugin.esp().clearOnQuit(event.getPlayer());
        plugin.staffChat().clearOnQuit(event.getPlayer());
        plugin.watch().clearOnQuit(event.getPlayer());
        plugin.analyzer().clearOnQuit(event.getPlayer());
        plugin.staffIndicator().clearOnQuit(event.getPlayer());
        plugin.freezeScoreboard().clearOnQuit(event.getPlayer());
        plugin.reports().clearOnQuit(event.getPlayer());
        plugin.buildMode().clearOnQuit(event.getPlayer());
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        resyncNextTick(event.getPlayer());
    }

    @EventHandler
    public void onChangeWorld(PlayerChangedWorldEvent event) {
        resyncNextTick(event.getPlayer());
    }

    private void resyncNextTick(org.bukkit.entity.Player player) {
        if (!plugin.vanish().isVanished(player)) {
            return;
        }
        // One tick later: the teleport/world-change needs to fully finish
        // (new chunks sent to nearby clients) before re-hiding sticks.
        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.vanish().refreshVisibility(player));
    }
}
