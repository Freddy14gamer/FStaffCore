package com.freddyold.fstaffcore.listeners;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.staff.StaffKit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Wires the hotbar kit items to their actions. Only fires when the player
 * is actually in staff mode, so having an ICE block for other reasons never
 * accidentally triggers freeze logic.
 */
public class StaffKitListener implements Listener {

    private final FStaffCore plugin;
    private final java.util.Set<java.util.UUID> pendingVanish = new java.util.HashSet<>();

    public StaffKitListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (!plugin.staffMode().isInStaffMode(player)) {
            return;
        }
        if (!(event.getRightClicked() instanceof Player target)) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        ItemStack inHand = player.getInventory().getItemInMainHand();
        String tool = StaffKit.tool(plugin, inHand);

        if (tool.equals("freeze")) {
            if (!player.hasPermission("fstaffmode.freeze")) {
                plugin.lang().send(player, "general.no-permission");
                return;
            }
            if (!com.freddyold.fstaffcore.util.StaffAuthorization.canExecute(player, "fstaffmode.freeze")) return;
            event.setCancelled(true);
            plugin.freeze().toggle(player, target);
            plugin.storage().logAction(player.getUniqueId().toString(), target.getUniqueId().toString(), "FREEZE_TOGGLE", null);
        } else if (tool.equals("analyzer")) {
            if (!player.hasPermission("fstaffmode.analyzer")) {
                plugin.lang().send(player, "general.no-permission");
                return;
            }
            event.setCancelled(true);
            plugin.analyzer().runAndReport(player, target);
        } else if (tool.equals("invsee")) {
            if (!player.hasPermission("fstaffmode.invsee")) {
                plugin.lang().send(player, "general.no-permission");
                return;
            }
            event.setCancelled(true);
            com.freddyold.fstaffcore.gui.InvseeGUI.open(player, target);
        }
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!plugin.staffMode().isInStaffMode(player)) {
            return;
        }
        // Solo la mano principal controla las herramientas.
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack inHand = event.getItem();
        if (inHand == null) {
            return;
        }
        String tool = StaffKit.tool(plugin, inHand);

        if (tool.equals("vanish")) {
            event.setCancelled(true);
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            if (!player.hasPermission("fstaffmode.vanish")) {
                plugin.lang().send(player, "general.no-permission");
                return;
            }
            if (!pendingVanish.add(player.getUniqueId())) return;
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                pendingVanish.remove(player.getUniqueId());
                if (com.freddyold.fstaffcore.util.StaffAuthorization.canView(player, "fstaffmode.vanish")
                        && plugin.staffMode().isInStaffMode(player)) plugin.vanish().toggleVanish(player);
            });
        } else if (tool.equals("random-tp")) {
            if (!player.hasPermission("fstaffmode.randomtp")) {
                plugin.lang().send(player, "general.no-permission");
                return;
            }
            event.setCancelled(true);
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            randomTeleport(player);
        } else if (tool.equals("teleport")) {
            event.setCancelled(true);
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            teleportToClickedBlock(player, event);
        }
    }

    private void teleportToClickedBlock(Player player, PlayerInteractEvent event) {
        if (!player.hasPermission("fstaffmode.teleport")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (event.getClickedBlock() == null) {
            return;
        }
        var loc = event.getClickedBlock().getLocation().add(0.5, 1, 0.5);
        loc.setYaw(player.getLocation().getYaw());
        loc.setPitch(player.getLocation().getPitch());
        player.teleport(loc);
    }

    /** Feeds the analyzer's rolling buffers - cheap append, no analysis runs here. */
    @EventHandler
    public void onMoveForAnalyzer(PlayerMoveEvent event) {
        plugin.analyzer().recordRotation(event);
    }

    private void randomTeleport(Player player) {
        var candidates = plugin.getServer().getOnlinePlayers().stream()
                .filter(p -> !p.equals(player))
                .toList();
        if (candidates.isEmpty()) {
            return;
        }
        Player randomTarget = candidates.get((int) (Math.random() * candidates.size()));
        player.teleport(randomTarget.getLocation());
    }
}
