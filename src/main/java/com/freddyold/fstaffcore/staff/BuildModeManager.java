package com.freddyold.fstaffcore.staff;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether a staff member has explicitly turned on "build mode" for their
 * current session - the difference between fstaffmode.creative.interact
 * being a permission an admin holds forever, and actually being allowed to
 * place/break/pick up/drop right now. A permission holder still starts
 * every staff session restricted like anyone else and has to opt in via
 * /fs build (or the axe in the kit) when they actually need to build.
 */
public class BuildModeManager {

    private final FStaffCore plugin;
    private final Set<UUID> enabled = ConcurrentHashMap.newKeySet();

    public BuildModeManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    /** Returns the new state after toggling, or null if the player lacks the permission entirely. */
    public Boolean toggle(Player player) {
        if (!plugin.staffMode().isInStaffMode(player) ||
                !com.freddyold.fstaffcore.util.StaffAuthorization.canExecute(player,"fstaffmode.creative.interact")) {
            return null;
        }
        if (enabled.remove(player.getUniqueId())) {
            return false;
        }
        enabled.add(player.getUniqueId());
        return true;
    }

    /** Always false if the player doesn't currently hold the permission, even if they toggled it on earlier and lost the permission since. */
    public boolean isEnabled(Player player) {
        return plugin.staffMode().isInStaffMode(player)
                && com.freddyold.fstaffcore.util.StaffAuthorization.canExecute(player,"fstaffmode.creative.interact")
                && enabled.contains(player.getUniqueId());
    }

    public void clearOnQuit(Player player) {
        enabled.remove(player.getUniqueId());
    }
}
