package com.freddyold.fstaffcore.vanish;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.staff.StaffKit;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Two independent tiers, as designed: normal vanish (hidden from regular
 * players, visible to other staff) and super vanish (hidden from everyone,
 * including regular staff - only other super-vanished/permission holders
 * can see them). Visibility is recalculated on every toggle and on join.
 *
 * By request, this does NOT apply a real Invisibility potion effect
 * anymore - creative mode plus player-hiding is considered enough. That
 * means a mob that already spotted a vanished player keeps its target
 * until clearMobTargeting()/startRetargetTask() catches up to it, rather
 * than never being able to target them at all.
 */
public class VanishManager {

    private final FStaffCore plugin;
    private final VanishState state = new VanishState();

    public VanishManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    public boolean isVanished(Player player) {
        return state.hidden(player.getUniqueId());
    }

    public boolean isSuperVanished(Player player) {
        return state.superHidden(player.getUniqueId());
    }

    public void toggleVanish(Player player) {
        plugin.lang().send(player, state.toggle(player.getUniqueId()) ? "vanish.enabled" : "vanish.disabled");
        afterToggle(player);
    }

    public void toggleSuperVanish(Player player) {
        plugin.lang().send(player, state.toggleSuper(player.getUniqueId()) ? "vanish.supervanish-enabled" : "vanish.supervanish-disabled");
        afterToggle(player);
    }

    private void afterToggle(Player player) {
        refreshVisibility(player);
        updateKitItem(player);
        plugin.getServer().getScheduler().runTask(plugin, () -> updateKitItem(player));
        plugin.staffIndicator().refreshEveryone();
        if (isVanished(player)) {
            clearMobTargeting(player);
        }
    }

    /**
     * Vanish no longer applies a real Invisibility potion effect (removed
     * on request - creative mode + player-hiding is considered enough),
     * so a mob that spots a vanished player keeps chasing until this runs.
     * Cleared once immediately on vanish, and swept periodically after
     * that by startRetargetTask() in case a mob starts a new chase later.
     */
    private void clearMobTargeting(Player player) {
        for (var entity : player.getNearbyEntities(32, 32, 32)) {
            if (entity instanceof Mob mob && player.equals(mob.getTarget())) {
                mob.setTarget(null);
            }
        }
    }

    private void updateKitItem(Player player) {
        if (player.isOnline() && plugin.getConfig().getBoolean("kit.items.vanish-dye.enabled", true)
                && plugin.staffMode().isInStaffMode(player)) {
            boolean found = false;
            for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
                if ("vanish".equals(StaffKit.tool(plugin, player.getInventory().getItem(slot)))) {
                    player.getInventory().setItem(slot, StaffKit.vanishDye(plugin, isVanished(player)));
                    found = true;
                }
            }
            if (!found && player.getInventory().getItem(StaffKit.vanishSlot(plugin)) == null) {
                player.getInventory().setItem(StaffKit.vanishSlot(plugin), StaffKit.vanishDye(plugin, isVanished(player)));
            }
        }
    }

    /**
     * Recomputes who can see the given vanished/super-vanished player
     * against every currently online player, respecting the two tiers.
     * Also called after teleports (see PlayerConnectionListener) since
     * Bukkit's hide/show state can get silently reset by chunk/world
     * transitions on teleport.
     */
    public void refreshVisibility(Player target) {
        boolean hidden = isVanished(target);
        boolean superHidden = isSuperVanished(target);

        for (Player viewer : plugin.getServer().getOnlinePlayers()) {
            refreshForViewer(viewer, target, hidden, superHidden);
        }
    }

    private void refreshForViewer(Player viewer, Player target, boolean hidden, boolean superHidden) {
        if (viewer.equals(target)) {
            return;
        }
        boolean visible = !hidden || (superHidden
                ? viewer.hasPermission("fstaffmode.supervanish")
                : plugin.staffMode().isInStaffMode(viewer));
        if (visible) {
            viewer.showPlayer(plugin, target);
        } else {
            viewer.hidePlayer(plugin, target);
        }
    }

    /** Al entrar un jugador solo se actualiza su propia vista. */
    public void applyVisibilityFor(Player newlyJoined) {
        Set<UUID> hiddenPlayers = state.hiddenPlayers();
        for (UUID uuid : hiddenPlayers) {
            Player vanishedPlayer = plugin.getServer().getPlayer(uuid);
            if (vanishedPlayer != null) {
                refreshForViewer(newlyJoined, vanishedPlayer, true, isSuperVanished(vanishedPlayer));
            }
        }
    }

    /** Recalcula la vista de quien entra o sale del modo staff. */
    public void refreshAllVanishedFor(Player viewer) {
        applyVisibilityFor(viewer);
    }

    public void clearOnQuit(Player player) {
        state.clear(player.getUniqueId());
    }

    public int vanishedCount() {
        return state.normalCount();
    }

    public int superVanishedCount() {
        return state.superCount();
    }

    private org.bukkit.scheduler.BukkitTask retargetTask;

    /**
     * Invisibility stops mobs from starting a NEW chase, but sound/smell
     * aggro (or a mob that spotted the player a split second before they
     * vanished) can still slip through. This sweeps every few seconds and
     * clears any mob still locked onto a vanished player - cheap since it
     * only runs while at least one player is actually vanished.
     */
    public void startRetargetTask() {
        if (retargetTask != null) {
            return;
        }
        retargetTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (state.empty()) {
                return;
            }
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                if (isVanished(player)) {
                    clearMobTargeting(player);
                }
            }
        }, 100L, 100L);
    }

    public void stopRetargetTask() {
        if (retargetTask != null) {
            retargetTask.cancel();
            retargetTask = null;
        }
    }
}
