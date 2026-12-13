package com.freddyold.fstaffcore.easteregg;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Muestra sorpresas privadas de una sola vez, si el propietario las permite. */
public class FreddyoldEasterEggListener implements Listener {

    private final FStaffCore plugin;

    public FreddyoldEasterEggListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!EasterEggPlan.matchesMention(event.getMessage())) return;
        EasterEggPlan.Secret secret = EasterEggPlan.secret(event.getMessage());
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!StaffAuthorization.sameSession(player)) return;
            if (secret != null) {
                if (EasterEggPlan.secretEffects(plugin.getConfig()).isEmpty()) return;
                plugin.easterEggs().tryTrigger("freddyold_secret_" + secret.name(), player,
                        () -> FreddyoldEasterEgg.secretIfEnabled(plugin, player, secret));
            } else if (!EasterEggPlan.mention(plugin.getConfig()).isEmpty()) {
                plugin.easterEggs().tryTrigger(FreddyoldEasterEgg.ID, player, () -> FreddyoldEasterEgg.applyIfEnabled(plugin, player));
            }
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (EasterEggPlan.join(plugin.getConfig(), player.getName()).isEmpty()) return;
        plugin.easterEggs().tryTrigger(FreddyoldEasterEgg.JOIN_ID, player, () -> { return FreddyoldEasterEgg.welcomeIfEnabled(plugin, player); });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.easterEggs().forget(event.getPlayer());
    }
}
