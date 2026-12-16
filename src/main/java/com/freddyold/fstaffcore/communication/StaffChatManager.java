package com.freddyold.fstaffcore.communication;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A private channel between staff members: while toggled on, a player's
 * normal chat messages are redirected here instead of the public chat
 * (see StaffChatListener). Reaches everyone online with fstaffmode.chat -
 * not just players currently active in staff mode, since coordinating
 * ("anyone free to check on X") is often exactly what happens before
 * someone actually enters staff mode, not only during it.
 */
public class StaffChatManager {

    private final FStaffCore plugin;
    private final Set<UUID> toggled = ConcurrentHashMap.newKeySet();

    public StaffChatManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    public boolean toggle(Player player) {
        if (toggled.remove(player.getUniqueId())) {
            return false;
        }
        toggled.add(player.getUniqueId());
        return true;
    }

    public boolean isToggled(Player player) {
        return toggled.contains(player.getUniqueId());
    }

    public void clearOnQuit(Player player) {
        toggled.remove(player.getUniqueId());
    }

    public void broadcast(Player sender, String message) {
        for (Player staff : plugin.getServer().getOnlinePlayers()) {
            if (staff.hasPermission("fstaffmode.chat")) {
                plugin.lang().send(staff, "staffchat.private-line", "player", sender.getName(), "message", message);
            }
        }
    }
}
