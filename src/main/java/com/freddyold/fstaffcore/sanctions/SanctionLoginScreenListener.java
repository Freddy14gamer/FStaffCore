package com.freddyold.fstaffcore.sanctions;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerLoginEvent;

/** Replaces only the text of an already denied login for bans owned by this plugin. */
public final class SanctionLoginScreenListener implements Listener {
    private final FStaffCore plugin;
    public SanctionLoginScreenListener(FStaffCore plugin) { this.plugin=plugin; }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void onLogin(PlayerLoginEvent event) {
        if (event.getResult()!=PlayerLoginEvent.Result.KICK_BANNED) return;
        var player=event.getPlayer();
        BanEntry<?> entry=plugin.getServer().getBanList(BanList.Type.NAME).getBanEntry(player.getName());
        long now=System.currentTimeMillis();
        if (!active(entry, now) && event.getAddress()!=null)
            entry=plugin.getServer().getBanList(BanList.Type.IP).getBanEntry(event.getAddress().getHostAddress());
        if (!active(entry, now) || !ownedSource(entry.getSource())) return;
        event.kickMessage(SanctionScreen.ban(plugin, player, entry.getReason(), entry.getExpiration()));
    }

    private static boolean active(BanEntry<?> entry, long now) {
        return entry!=null && (entry.getExpiration()==null || entry.getExpiration().getTime()>now);
    }

    static boolean ownedSource(String source) {
        if (source==null || !source.startsWith("FStaffCore:")) return false;
        try { return java.util.UUID.fromString(source.substring("FStaffCore:".length())).toString()
                .equals(source.substring("FStaffCore:".length())); }
        catch (IllegalArgumentException ignored) { return false; }
    }
}
