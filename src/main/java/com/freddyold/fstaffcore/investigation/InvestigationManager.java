package com.freddyold.fstaffcore.investigation;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which players are currently flagged as "under investigation" and
 * by whom, so a second staff member trying to investigate the same person
 * gets warned instead of silently duplicating work. The visual marker is a
 * particle sent per-player (Player#spawnParticle only reaches that one
 * client), so only staff members actually see it - never regular players.
 */
public class InvestigationManager {

    private final FStaffCore plugin;
    private final Map<UUID, UUID> investigating = new ConcurrentHashMap<>();
    private BukkitTask markerTask;

    public InvestigationManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    /**
     * Returns true if the toggle resulted in the target being marked,
     * false if it was unmarked. If someone else is already investigating
     * the target, nothing changes and both staff members are notified.
     */
    public boolean toggle(Player staff, Player target) {
        UUID targetId = target.getUniqueId();
        UUID currentInvestigator = investigating.get(targetId);

        if (currentInvestigator == null) {
            investigating.put(targetId, staff.getUniqueId());
            plugin.lang().send(staff, "investigation.now-marked", "player", target.getName());
            return true;
        }

        if (currentInvestigator.equals(staff.getUniqueId())) {
            investigating.remove(targetId);
            plugin.lang().send(staff, "investigation.unmarked", "player", target.getName());
            return false;
        }

        // Someone else already has this target - this is the duplicate-
        // investigation case, notify both sides instead of overwriting.
        Player original = plugin.getServer().getPlayer(currentInvestigator);
        String originalName = original != null ? original.getName() : "otro staff";
        plugin.lang().send(staff, "investigation.already-marked", "player", target.getName(), "staff", originalName);
        if (original != null && plugin.getConfig().getBoolean("supervision.duplicate-investigation-alert", true)) {
            plugin.lang().send(original, "investigation.duplicate-alert", "staff", staff.getName(), "player", target.getName());
        }
        return true;
    }

    public boolean isInvestigating(Player target) {
        return investigating.containsKey(target.getUniqueId());
    }

    public int count() {
        return investigating.size();
    }

    public void clearOnQuit(Player player) {
        UUID id = player.getUniqueId();
        // Libera tanto su revision como las que estaba atendiendo ese staff.
        investigating.entrySet().removeIf(entry -> entry.getKey().equals(id) || entry.getValue().equals(id));
    }

    /** Starts the repeating task that renders the staff-only marker particle. */
    public void startMarkerTask() {
        if (markerTask != null) return;
        if (!plugin.getConfig().getBoolean("investigation.markers-enabled", true)) return;
        long interval = Math.max(5, plugin.getConfig().getLong("investigation.marker-interval-ticks", 20));
        double distance = plugin.getConfig().getDouble("investigation.max-distance-blocks", 128);
        double radiusSquared = distance * distance;
        Particle particle = resolveParticle();

        markerTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (investigating.isEmpty()) {
                return;
            }
            for (UUID targetId : investigating.keySet()) {
                Player target = plugin.getServer().getPlayer(targetId);
                if (target == null) {
                    continue;
                }
                var location = target.getLocation().add(0, 2.2, 0);
                for (UUID staffId : plugin.staffMode().getActiveSessions().keySet()) {
                    Player staff = plugin.getServer().getPlayer(staffId);
                    if (staff != null && staff != target && staff.hasPermission("fstaffmode.use") && staff.canSee(target)
                            && staff.getWorld() == target.getWorld() && staff.getLocation().distanceSquared(location) <= radiusSquared) {
                        staff.spawnParticle(particle, location, 1, 0, 0, 0, 0);
                    }
                }
            }
        }, interval, interval);
    }

    public void stopMarkerTask() {
        if (markerTask != null) {
            markerTask.cancel();
            markerTask = null;
        }
    }

    private Particle resolveParticle() {
        String configured = plugin.getConfig().getString("investigation.marker-particle", "SPELL_WITCH");
        try {
            return com.freddyold.fstaffcore.util.PaperEffects.particle(configured);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Partícula de investigación inválida en config.yml: " + configured + ". Usando SPELL_WITCH.");
            return com.freddyold.fstaffcore.util.PaperEffects.particle("WITCH");
        }
    }
}
