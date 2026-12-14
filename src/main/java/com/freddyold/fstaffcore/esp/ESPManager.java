package com.freddyold.fstaffcore.esp;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which staff members have ESP toggled on. Like the investigation
 * marker, this uses a per-player particle (Player#spawnParticle only
 * reaches that one client) rather than a true through-walls glow: a real
 * glow-through-walls effect needs per-player entity metadata packets,
 * which requires a packet library (e.g. ProtocolLib) this plugin doesn't
 * depend on. The particle marker is the closest honest equivalent without
 * adding that dependency.
 */
public class ESPManager {

    private final FStaffCore plugin;
    private final Set<UUID> enabled = ConcurrentHashMap.newKeySet();
    private BukkitTask task;

    public ESPManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    public boolean toggle(Player staff) {
        if (enabled.remove(staff.getUniqueId())) {
            return false;
        }
        enabled.add(staff.getUniqueId());
        return true;
    }

    public boolean isEnabled(Player staff) {
        return enabled.contains(staff.getUniqueId());
    }

    public void clearOnQuit(Player player) {
        enabled.remove(player.getUniqueId());
    }

    public void startTask() {
        if (task != null) {
            return;
        }
        long interval = Math.max(5L, plugin.getConfig().getLong("esp.marker-interval-ticks", 10));
        double distance = plugin.getConfig().getDouble("esp.max-distance-blocks", 128.0);
        if (!Double.isFinite(distance) || distance < 1.0) {
            distance = 128.0;
        }
        double maxDistanceSquared = Math.min(distance, 1024.0) * Math.min(distance, 1024.0);
        Particle particle = resolveParticle();

        task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (enabled.isEmpty()) {
                return;
            }
            for (UUID staffId : enabled) {
                Player staff = plugin.getServer().getPlayer(staffId);
                if (staff == null) {
                    continue;
                }
                var staffLocation = staff.getLocation();
                for (Player target : plugin.getServer().getOnlinePlayers()) {
                    if (target.equals(staff) || target.getWorld() != staff.getWorld() || !staff.canSee(target)) {
                        continue;
                    }
                    var location = target.getLocation();
                    if (staffLocation.distanceSquared(location) > maxDistanceSquared) {
                        continue;
                    }
                    staff.spawnParticle(particle, location.add(0, 1, 0), 1, 0, 0, 0, 0);
                }
            }
        }, interval, interval);
    }

    public void stopTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        enabled.clear();
    }

    public void reloadTask() {
        if (task != null) { task.cancel(); task = null; }
        startTask();
    }

    private Particle resolveParticle() {
        String configured = plugin.getConfig().getString("esp.marker-particle", "END_ROD");
        try {
            return com.freddyold.fstaffcore.util.PaperEffects.particle(configured);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Partícula de ESP inválida en config.yml: " + configured + ". Usando END_ROD.");
            return Particle.END_ROD;
        }
    }
}
