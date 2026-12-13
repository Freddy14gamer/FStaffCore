package com.freddyold.fstaffcore.analyzer;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;

/** Feeds the analyzer's knockback and reaction-time checks whenever a player takes damage. */
public class AnalyzerCombatListener implements Listener {

    private final FStaffCore plugin;

    public AnalyzerCombatListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && !event.isCancelled()) {
            plugin.analyzer().recordDamageTaken(player);
        }
    }
}
