package com.freddyold.fstaffcore.vanish;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.gui.ReadOnlyContainerGUI;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.EnumSet;
import java.util.Set;

/**
 * While vanished, opening a world container never actually opens it -
 * no lid animation, no sound, nothing for anyone nearby to notice. The
 * player instead sees an inert clone of its contents (see
 * ReadOnlyContainerGUI), so they can look without tipping off whoever
 * they might be investigating. Applies regardless of
 * fstaffmode.creative.interact - the point here is staying unnoticed, not
 * whether editing would otherwise be allowed.
 */
public class VanishContainerPeekListener implements Listener {

    private static final Set<InventoryType> CONTAINER_TYPES = EnumSet.of(
            InventoryType.CHEST, InventoryType.BARREL, InventoryType.SHULKER_BOX,
            InventoryType.ENDER_CHEST, InventoryType.HOPPER, InventoryType.DROPPER,
            InventoryType.FURNACE, InventoryType.BLAST_FURNACE, InventoryType.SMOKER,
            InventoryType.BREWING
    );

    private final FStaffCore plugin;

    public VanishContainerPeekListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        if (!com.freddyold.fstaffcore.staff.StaffKit.tool(plugin, event.getItem()).isEmpty()
                || event.useInteractedBlock() == Event.Result.DENY) return;
        if (!canPeek(player)) {
            return;
        }

        Inventory source = sourceInventory(player, event.getClickedBlock());
        if (source == null || !CONTAINER_TYPES.contains(source.getType())) {
            return;
        }

        event.setCancelled(true);
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        openPeek(player, source);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        // Critical check, first: without this, opening OUR OWN read-only
        // clone (itself a chest-type inventory) would fire this same event
        // again and get treated as "yet another container to substitute" -
        // infinitely, once per tick, until the server dies. This is not
        // hypothetical - it happened. See FStaffGuiHolder's javadoc.
        if (event.getInventory().getHolder() instanceof com.freddyold.fstaffcore.gui.FStaffGuiHolder) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player) || !canPeek(player)) {
            return;
        }
        if (!CONTAINER_TYPES.contains(event.getInventory().getType())) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof org.bukkit.block.BlockState)
                && event.getInventory().getType() != InventoryType.ENDER_CHEST
                && !(event.getInventory().getHolder() instanceof org.bukkit.block.DoubleChest)) return;
        event.setCancelled(true);
        openPeek(player, event.getInventory());
    }

    private boolean canPeek(Player player) {
        return plugin.getConfig().getBoolean("vanish.silent-peek.enabled", true)
                && com.freddyold.fstaffcore.util.StaffAuthorization.sameSession(player)
                && plugin.staffMode().isInStaffMode(player)
                && plugin.vanish().isVanished(player);
    }

    private Inventory sourceInventory(Player player, Block block) {
        if (block == null) {
            return null;
        }
        if (block.getType() == Material.ENDER_CHEST) {
            return player.getEnderChest();
        }
        if (block.getState() instanceof InventoryHolder holder) {
            return holder.getInventory();
        }
        return null;
    }

    private void openPeek(Player player, Inventory source) {
        var title = MiniMessage.miniMessage().deserialize("<dark_gray>"
                + MiniMessage.miniMessage().escapeTags(player.getWorld().getName()) + "</dark_gray>");
        var original = player.getOpenInventory().getTopInventory();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || !canPeek(player) || player.getOpenInventory().getTopInventory() != original) return;
            ReadOnlyContainerGUI.open(player, source, title);
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof com.freddyold.fstaffcore.gui.ReadOnlyContainerGUIHolder
                    && plugin.getConfig().getBoolean("vanish.silent-peek.chat-notification", true)) {
                plugin.lang().send(player, "vanish.silent-container-peek");
            }
        });
    }
}
