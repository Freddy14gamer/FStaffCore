package com.freddyold.fstaffcore.staff;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Owns the lifecycle of "staff mode" for every online player: entering,
 * leaving, saving/restoring inventory + gamemode, and tracking who is
 * currently active so other managers (freeze, vanish, gui) can query it.
 *
 * A session SURVIVES a disconnect on purpose: staff kept getting dropped
 * back into survival mid-air on reconnect (their session ended at
 * disconnect, so the next join found them in creative from before with no
 * session tracking it, and the first /fs press restored them into
 * survival at whatever height they were flying at - sometimes fatal).
 * Now the session just stays keyed by UUID (valid across reconnects,
 * since it holds plain data, not a live Player reference) and
 * resumeIfNeeded() re-affirms it on join instead of ending it on quit.
 */
public class StaffModeManager {

    private final FStaffCore plugin;
    private final StaffSessionStore recovery;
    private final Map<UUID, StaffSession> activeSessions = new ConcurrentHashMap<>();

    public StaffModeManager(FStaffCore plugin) {
        this.plugin = plugin;
        this.recovery = new StaffSessionStore(plugin.getDataFolder().toPath().resolve("staff-recovery"));
    }

    public boolean isInStaffMode(Player player) {
        return activeSessions.containsKey(player.getUniqueId());
    }

    public StaffSession getSession(Player player) {
        return activeSessions.get(player.getUniqueId());
    }

    public Map<UUID, StaffSession> getActiveSessions() {
        return activeSessions;
    }

    /**
     * Toggles staff mode for a player. Returns true if the player is now
     * IN staff mode after the call, false if they just left it.
     */
    public boolean toggle(Player player) {
        if (isInStaffMode(player)) {
            leave(player);
            return false;
        } else {
            enter(player);
            return isInStaffMode(player);
        }
    }

    public void enter(Player player) {
        if (isInStaffMode(player)) {
            return;
        }

        if (recovery.exists(player.getUniqueId()) && !restorePending(player)) return;
        purgeOrphanKit(player);
        StaffSession session = new StaffSession(
                player.getUniqueId(),
                copyItems(player.getInventory().getContents()),
                copyItems(player.getInventory().getArmorContents()),
                player.getGameMode(),
                player.getLocation().clone(),
                System.currentTimeMillis()
        );
        try {
            recovery.save(session);
        } catch (java.io.IOException ex) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Could not save pre-staff inventory.", ex);
            plugin.lang().send(player, "staffmode.snapshot-error");
            return;
        }
        activeSessions.put(player.getUniqueId(), session);
        applyStaffState(player);

        boolean fakeleaveEnabled = plugin.getConfig().getBoolean("general.auto-fakeleave-on-enter", false)
                && !player.hasPermission("fstaffmode.fakeleave.bypass");
        if (fakeleaveEnabled) {
            plugin.getServer().broadcast(
                    plugin.lang().component(player, "fakeleave.quit-message", "player", player.getName())
            );
        }
        // Entering staff mode always vanishes - not just when fakeleave is
        // on, which used to be the only path to it.
        if (!plugin.vanish().isVanished(player)) {
            plugin.vanish().toggleVanish(player);
        }

        plugin.lang().send(player, "staffmode.enter");
        com.freddyold.fstaffcore.reports.ReportStatus.remind(plugin,player);
        plugin.watch().notify(player.getUniqueId(), "entró en modo staff");
        // Tier-1 vanish visibility depends on the VIEWER being staff - now that
        // this player is staff, previously-vanished colleagues should become
        // visible to them.
        plugin.vanish().refreshAllVanishedFor(player);
        plugin.staffIndicator().refreshEveryone();
    }

    /** Creative + kit, factored out so both enter() and the reconnect path in resumeIfNeeded() apply it identically. */
    private void applyStaffState(Player player) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(new ItemStack[4]);
        // Creative so staff can fly/inspect freely; StaffModeRestrictionListener
        // still blocks placing/breaking/picking up/dropping unless the player
        // has fstaffmode.creative.interact - creative mode alone would otherwise
        // let staff grief or hoard items while "just observing".
        player.setGameMode(GameMode.CREATIVE);
        StaffKit.give(plugin, player);
    }

    /**
     * Leaves staff mode where the player currently stands - no teleport
     * back to wherever they were before entering. Inventory and gamemode
     * still get restored (that part stays a safety net; skipping it would
     * let creative-acquired items slip into survival).
     */
    public void leave(Player player) {
        StaffSession session = activeSessions.remove(player.getUniqueId());
        if (session == null) {
            return;
        }

        plugin.buildMode().clearOnQuit(player);
        restoreInventory(player, session);
        finishRecovery(player);

        plugin.storage().logSessionComplete(player.getUniqueId().toString(), session.enteredAtMillis(), System.currentTimeMillis());
        plugin.watch().notify(player.getUniqueId(), "salió del modo staff");
        plugin.lang().send(player, "staffmode.leave");
        // Mirror image of the join-time refresh: this player stops being
        // staff, so they should stop seeing tier-1 vanished colleagues.
        plugin.vanish().refreshAllVanishedFor(player);
        plugin.staffIndicator().refreshEveryone();
    }

    /**
     * Called from onDisable so nobody loses their real inventory if the
     * server stops while staff are mid-session - unlike a normal
     * disconnect, the server isn't coming back up in a few seconds, so
     * there's no "resume on reconnect" to lean on here.
     */
    public void restoreAllOnShutdown() {
        for (UUID uuid : activeSessions.keySet()) {
            Player player = plugin.getServer().getPlayer(uuid);
            if (player != null) {
                leave(player);
            }
        }
    }

    /**
     * Deliberately does nothing to the player's state - the session stays
     * in activeSessions (keyed by UUID, so it's still valid whenever they
     * reconnect) and resumeIfNeeded() picks it back up on join.
     */
    public void handleDisconnect(Player player) {
        // Intentionally empty - see class javadoc for why.
    }

    /**
     * Called on join: if this player disconnected while in staff mode,
     * either quietly resume it (re-apply creative + kit, in case anything
     * about their on-disk data changed) or, if they no longer have
     * fstaffmode.use, fall back to a full safety restore instead of
     * leaving them stuck in creative with no way to toggle out normally.
     */
    public void resumeIfNeeded(Player player) {
        StaffSession session = activeSessions.get(player.getUniqueId());
        if (session == null) {
            if (recovery.exists(player.getUniqueId())) restorePending(player);
            else purgeOrphanKit(player);
            return;
        }
        if (player.hasPermission("fstaffmode.use")) {
            applyStaffState(player);
            plugin.lang().send(player, "staffmode.resumed");
        } else {
            activeSessions.remove(player.getUniqueId());
            plugin.buildMode().clearOnQuit(player);
            restoreInventory(player, session);
            finishRecovery(player);
            plugin.storage().logSessionComplete(player.getUniqueId().toString(), session.enteredAtMillis(), System.currentTimeMillis());
        }
    }
    private static ItemStack[] copyItems(ItemStack[] items) {
        return java.util.Arrays.stream(items).map(item -> item == null ? null : item.clone()).toArray(ItemStack[]::new);
    }

    private void restoreInventory(Player player, StaffSession session) {
        player.getInventory().setContents(copyItems(session.savedInventory()));
        player.getInventory().setArmorContents(copyItems(session.savedArmor()));
        player.setGameMode(session.savedGameMode());
        purgeOrphanKit(player);
    }

    private boolean restorePending(Player player) {
        try {
            StaffSession snapshot = recovery.read(player.getUniqueId());
            restoreInventory(player, snapshot);
            if (!finishRecovery(player)) return false;
            plugin.lang().send(player, "staffmode.recovered");
            return true;
        } catch (java.io.IOException | IllegalArgumentException ex) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Could not restore pre-staff inventory; snapshot kept.", ex);
            plugin.lang().send(player, "staffmode.recovery-error");
            return false;
        }
    }

    private boolean finishRecovery(Player player) {
        if (!recovery.exists(player.getUniqueId())) return true;
        try {
            player.saveData();
            recovery.remove(player.getUniqueId());
            return true;
        } catch (java.io.IOException | RuntimeException ex) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Could not complete staff inventory recovery; snapshot kept.", ex);
            return false;
        }
    }

    /** An old build may have left a kit behind with no recoverable snapshot.
     * Remove only items tagged by our kit, never ordinary items of the same material. */
    private void purgeOrphanKit(Player player) {
        var inventory = player.getInventory();
        ItemStack[] slots = inventory.getContents();
        for (int i = 0; i < slots.length; i++) {
            if (StaffKit.isKitItem(plugin, slots[i])) inventory.setItem(i, null);
        }
        if (StaffKit.isKitItem(plugin, player.getItemOnCursor())) player.setItemOnCursor(null);
    }
}
