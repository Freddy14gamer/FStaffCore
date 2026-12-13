package com.freddyold.fstaffcore.staff;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;

import java.util.EnumSet;
import java.util.Set;

/**
 * Creative mode alone would let staff place/break blocks, hoard picked-up
 * items, or drop them - none of which fits "just observing the server".
 * Everything here is blocked while in staff mode UNLESS the player has
 * fstaffmode.creative.interact, a permission meant to be handed out
 * deliberately (e.g. to a builder-admin), not by default.
 */
public class StaffModeRestrictionListener implements Listener {

    /** Container-like inventories staff can LOOK into but not take from while restricted. */
    private static final Set<InventoryType> RESTRICTED_CONTAINER_TYPES = EnumSet.of(
            InventoryType.CHEST, InventoryType.BARREL, InventoryType.SHULKER_BOX,
            InventoryType.ENDER_CHEST, InventoryType.HOPPER, InventoryType.DROPPER,
            InventoryType.FURNACE, InventoryType.BLAST_FURNACE, InventoryType.SMOKER,
            InventoryType.BREWING
    );

    private final FStaffCore plugin;

    public StaffModeRestrictionListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        if (restricted(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        if (restricted(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPickup(PlayerAttemptPickupItemEvent event) {
        if (restricted(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    /**
     * Kit tools never get to exist as world items, staff-mode restricted
     * or not - they'd just clutter the ground while a build-mode staff
     * member is working. A REAL item (creative-acquired or otherwise) is
     * still subject to the normal restricted() check below.
     */
    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (!plugin.staffMode().isInStaffMode(player)) {
            return;
        }
        if (StaffKit.isKitItem(plugin, event.getItemDrop().getItemStack())) {
            event.getItemDrop().remove();
            return;
        }
        if (restricted(player)) {
            event.setCancelled(true);
        }
    }

    /** Staff observing shouldn't be fighting anything - mobs, other players, anything. */
    @EventHandler
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && restricted(player)) {
            event.setCancelled(true);
        }
    }

    /**
     * Creative-mode item interactions (grabbing from the creative menu,
     * dropping/re-picking items) can trigger vanilla advancements - those
     * popping up mid-investigation looks broken and has nothing to do
     * with the player's real progress, so they're suppressed the entire
     * time someone is in staff mode, restricted or not.
     */
    @EventHandler
    public void onAdvancement(PlayerAdvancementDoneEvent event) {
        if (plugin.staffMode().isInStaffMode(event.getPlayer())) {
            event.getPlayer().getAdvancementProgress(event.getAdvancement()).getAwardedCriteria()
                    .forEach(criterion -> event.getPlayer().getAdvancementProgress(event.getAdvancement()).revokeCriteria(criterion));
        }
    }

    /**
     * Lets a restricted staff member open and look at a world chest/barrel/
     * etc. (InventoryOpenEvent is never touched) but blocks moving items
     * out of - or into - it. Only applies to real world containers; our
     * own custom GUIs (sanctions, config, invsee...) already cancel their
     * own clicks before this ever matters.
     */
    @EventHandler
    public void onContainerClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !restricted(player)) {
            return;
        }
        if (event.getClickedInventory() != null && RESTRICTED_CONTAINER_TYPES.contains(event.getClickedInventory().getType())) {
            event.setCancelled(true);
        }
    }

    private boolean restricted(Player player) {
        return plugin.staffMode().isInStaffMode(player) && !plugin.buildMode().isEnabled(player);
    }
}
