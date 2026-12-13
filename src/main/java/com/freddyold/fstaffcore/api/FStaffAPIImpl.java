package com.freddyold.fstaffcore.api;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Thin wrapper: every method just delegates to the manager that already owns that answer. */
public class FStaffAPIImpl implements FStaffAPI {

    private final FStaffCore plugin;

    public FStaffAPIImpl(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean isInStaffMode(UUID playerUuid) {
        return plugin.staffMode().getActiveSessions().containsKey(playerUuid);
    }

    @Override
    public boolean isVanished(UUID playerUuid) {
        Player player = plugin.getServer().getPlayer(playerUuid);
        return player != null && plugin.vanish().isVanished(player);
    }

    @Override
    public boolean isSuperVanished(UUID playerUuid) {
        Player player = plugin.getServer().getPlayer(playerUuid);
        return player != null && plugin.vanish().isSuperVanished(player);
    }

    @Override
    public int onlineStaffCount() {
        return plugin.staffMode().getActiveSessions().size();
    }
}
