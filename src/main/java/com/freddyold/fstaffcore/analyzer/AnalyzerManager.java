package com.freddyold.fstaffcore.analyzer;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.util.Vector;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Guarda muestras cortas de actividad; los chequeos completos se ejecutan bajo demanda. */
public class AnalyzerManager {

    private final FStaffCore plugin;
    private final Map<UUID, PlayerActivityBuffer> buffers = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastCheckAt = new ConcurrentHashMap<>();
    private final Map<UUID, Double> lastKnockback = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastKnockbackAt = new ConcurrentHashMap<>();
    private final Map<UUID, Long> pendingDamageAt = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastReactionMs = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastReactionAt = new ConcurrentHashMap<>();
    private final Set<UUID> pendingVelocitySamples = ConcurrentHashMap.newKeySet();
    private BukkitTask cleanupTask;

    public AnalyzerManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    /** Called from AnalyzerCombatListener when the target takes damage - starts both the knockback and reaction-time measurements. */
    public void recordDamageTaken(Player player) {
        UUID uuid = player.getUniqueId();
        if (plugin.getConfig().getBoolean("analyzer.checks.reaction-time", true)) {
            pendingDamageAt.put(uuid, System.currentTimeMillis());
        }
        if (!plugin.getConfig().getBoolean("analyzer.checks.knockback", true)
                || !pendingVelocitySamples.add(uuid)) {
            return;
        }
        // Velocity only reflects the knockback push one tick after the
        // damage event actually applies it.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!pendingVelocitySamples.remove(uuid) || !player.isOnline()) {
                return;
            }
            lastKnockback.put(uuid, player.getVelocity().length());
            lastKnockbackAt.put(uuid, System.currentTimeMillis());
        });
    }

    /** Called from AnalyzerClickListener - if this swing follows a recent hit, that gap is the reaction time. */
    public void recordSwingForReaction(Player player) {
        Long damageAt = pendingDamageAt.remove(player.getUniqueId());
        if (damageAt == null) {
            return;
        }
        long reaction = System.currentTimeMillis() - damageAt;
        if (reaction < 5000) {
            lastReactionMs.put(player.getUniqueId(), reaction);
            lastReactionAt.put(player.getUniqueId(), System.currentTimeMillis());
        }
    }

    public void clearOnQuit(Player player) {
        UUID uuid = player.getUniqueId();
        buffers.remove(uuid);
        lastCheckAt.remove(uuid);
        lastKnockback.remove(uuid);
        lastKnockbackAt.remove(uuid);
        pendingDamageAt.remove(uuid);
        lastReactionMs.remove(uuid);
        lastReactionAt.remove(uuid);
        pendingVelocitySamples.remove(uuid);
    }

    /** Called from a click listener - cheap, just appends a timestamp. */
    public void recordClick(Player player) {
        if (!plugin.getConfig().getBoolean("analyzer.checks.cps", true)) {
            return;
        }
        PlayerActivityBuffer buffer = buffers.computeIfAbsent(player.getUniqueId(), id -> new PlayerActivityBuffer());
        buffer.lastActivityAt = System.currentTimeMillis();
        buffer.clickTimestamps.addLast(buffer.lastActivityAt);
        trimOld(buffer.clickTimestamps);
        // Limita la memoria incluso si un cliente envia demasiados paquetes.
        while (buffer.clickTimestamps.size() > 4096) {
            buffer.clickTimestamps.pollFirst();
        }
    }

    /** Called from a move listener - only records yaw/pitch deltas, cheap. */
    public void recordRotation(PlayerMoveEvent event) {
        if (!plugin.getConfig().getBoolean("analyzer.checks.rotation", true) || event.getTo() == null) {
            return;
        }
        if (event.getFrom().getYaw() == event.getTo().getYaw()
                && event.getFrom().getPitch() == event.getTo().getPitch()) {
            return;
        }
        PlayerActivityBuffer buffer = buffers.computeIfAbsent(event.getPlayer().getUniqueId(), id -> new PlayerActivityBuffer());
        buffer.lastActivityAt = System.currentTimeMillis();
        float yawDelta = Math.abs(event.getTo().getYaw() - event.getFrom().getYaw());
        buffer.rotationDeltas.addLast(yawDelta);
        trimOldFloats(buffer.rotationDeltas);
    }

    public boolean isOnCooldown(Player staff) {
        long cooldownMs = plugin.getConfig().getLong("analyzer.cooldown-seconds", 5) * 1000L;
        Long last = lastCheckAt.get(staff.getUniqueId());
        return last != null && (System.currentTimeMillis() - last) < cooldownMs;
    }

    /**
     * Single entry point used by both the hotbar item and the dashboard
     * panel, so "run the analyzer and show the result" only exists once in
     * the whole plugin. Returns false (and sends nothing) if on cooldown.
     */
    public boolean runAndReport(Player staff, Player target) {
        if (isOnCooldown(staff)) {
            return false;
        }
        lastCheckAt.put(staff.getUniqueId(), System.currentTimeMillis());
        plugin.lang().send(staff, "analyzer.running", "player", target.getName());
        AnalyzerResult result = analyze(target);

        staff.sendMessage(plugin.lang().chatComponent(staff, "analyzer.result-header", "player", result.getTargetName()));
        result.getChecks().forEach((check, value) ->
                staff.sendMessage(plugin.lang().chatComponent(staff, "analyzer.result-line", "check", check, "value", value)));

        plugin.storage().logAction(staff.getUniqueId().toString(), target.getUniqueId().toString(), "ANALYZE", null);
        return true;
    }

    /**
     * Runs all enabled checks synchronously (all of them are cheap - no I/O)
     * and returns a formatted result. Called only when a staff member
     * right-clicks a target with the analyzer item, never in a loop.
     */
    public AnalyzerResult analyze(Player target) {
        var config = plugin.getConfig();
        PlayerActivityBuffer buffer = buffers.get(target.getUniqueId());

        AnalyzerResult result = new AnalyzerResult(target.getName());

        if (config.getBoolean("analyzer.checks.ping", true)) {
            result.put("Ping", target.getPing() + "ms");
        }
        if (config.getBoolean("analyzer.checks.cps", true)) {
            int clicks = 0;
            if (buffer != null) {
                trimOld(buffer.clickTimestamps);
                long cutoff = System.currentTimeMillis() - 1000L;
                for (Long timestamp : buffer.clickTimestamps) {
                    if (timestamp >= cutoff) {
                        clicks++;
                    }
                }
            }
            result.put("CPS", String.valueOf(clicks));
        }
        if (config.getBoolean("analyzer.checks.speed", true)) {
            double speed = estimateSpeed(target);
            result.put("Velocidad", String.format("%.2f", speed));
        }
        if (config.getBoolean("analyzer.checks.rotation", true)) {
            double avgYawDelta = buffer == null ? 0
                    : buffer.rotationDeltas.stream().mapToDouble(Float::doubleValue).average().orElse(0);
            result.put("Rotación", String.format("%.1f°/mov", avgYawDelta));
        }
        if (config.getBoolean("analyzer.checks.knockback", true)) {
            Long at = lastKnockbackAt.get(target.getUniqueId());
            if (at != null && System.currentTimeMillis() - at < 30_000) {
                result.put("Knockback", String.format("%.2f", lastKnockback.get(target.getUniqueId())));
            } else {
                result.put("Knockback", "Sin datos recientes (necesita recibir daño)");
            }
        }
        if (config.getBoolean("analyzer.checks.reaction-time", true)) {
            Long at = lastReactionAt.get(target.getUniqueId());
            if (at != null && System.currentTimeMillis() - at < 30_000) {
                result.put("Tiempo de reacción", lastReactionMs.get(target.getUniqueId()) + "ms");
            } else {
                result.put("Tiempo de reacción", "Sin datos recientes");
            }
        }

        return result;
    }

    private double estimateSpeed(Player player) {
        Vector velocity = player.getVelocity();
        return velocity.length();
    }

    private void trimOld(Deque<Long> timestamps) {
        long windowMs = bufferWindowMillis();
        long cutoff = System.currentTimeMillis() - windowMs;
        while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
            timestamps.pollFirst();
        }
    }

    private void trimOldFloats(Deque<Float> deltas) {
        int maxSize = 50;
        while (deltas.size() > maxSize) {
            deltas.pollFirst();
        }
    }

    /**
     * Runs the analyzer on two targets and prints both results one after
     * another so the staff member can eyeball similar patterns (e.g. two
     * accounts with suspiciously matching CPS/rotation, a common tell for
     * alt accounts) without switching between two separate /fs commands.
     */
    public void compareAndReport(Player staff, Player target1, Player target2) {
        if (isOnCooldown(staff)) {
            return;
        }
        lastCheckAt.put(staff.getUniqueId(), System.currentTimeMillis());
        plugin.lang().send(staff, "analyzer.running", "player", target1.getName() + " vs " + target2.getName());
        AnalyzerResult result1 = analyze(target1);
        AnalyzerResult result2 = analyze(target2);

        staff.sendMessage(plugin.lang().chatComponent(staff, "analyzer.result-header", "player", result1.getTargetName()));
        result1.getChecks().forEach((check, value) ->
                staff.sendMessage(plugin.lang().chatComponent(staff, "analyzer.result-line", "check", check, "value", value)));

        staff.sendMessage(plugin.lang().chatComponent(staff, "analyzer.result-header", "player", result2.getTargetName()));
        result2.getChecks().forEach((check, value) ->
                staff.sendMessage(plugin.lang().chatComponent(staff, "analyzer.result-line", "check", check, "value", value)));

        plugin.storage().logAction(staff.getUniqueId().toString(), target1.getUniqueId().toString(), "COMPARE", target2.getName());
    }

    /** Descarta muestras inactivas y mediciones que ya no sirven para el analisis. */
    public void cleanupUnwatched() {
        long now = System.currentTimeMillis();
        long cutoff = now - bufferWindowMillis();
        buffers.entrySet().removeIf(entry -> entry.getValue().lastActivityAt < cutoff);
        pendingDamageAt.entrySet().removeIf(entry -> now - entry.getValue() >= 5000L);
        lastKnockbackAt.entrySet().removeIf(entry -> {
            if (now - entry.getValue() < 30_000L) return false;
            lastKnockback.remove(entry.getKey());
            return true;
        });
        lastReactionAt.entrySet().removeIf(entry -> {
            if (now - entry.getValue() < 30_000L) return false;
            lastReactionMs.remove(entry.getKey());
            return true;
        });
    }

    private long bufferWindowMillis() {
        return Math.max(1L, Math.min(60L, plugin.getConfig().getLong("analyzer.buffer-seconds", 3))) * 1000L;
    }

    public void startCleanupTask() {
        if (cleanupTask == null) {
            cleanupTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::cleanupUnwatched, 200L, 200L);
        }
    }

    public void stopCleanupTask() {
        if (cleanupTask != null) {
            cleanupTask.cancel();
            cleanupTask = null;
        }
        buffers.clear();
        lastCheckAt.clear();
        lastKnockback.clear();
        lastKnockbackAt.clear();
        pendingDamageAt.clear();
        lastReactionMs.clear();
        lastReactionAt.clear();
        pendingVelocitySamples.clear();
    }

    private static class PlayerActivityBuffer {
        final Deque<Long> clickTimestamps = new ArrayDeque<>();
        final Deque<Float> rotationDeltas = new ArrayDeque<>();
        long lastActivityAt;
    }
}
