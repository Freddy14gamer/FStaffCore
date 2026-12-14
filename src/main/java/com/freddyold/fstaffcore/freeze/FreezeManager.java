package com.freddyold.fstaffcore.freeze;

import com.freddyold.fstaffcore.FStaffCore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which players are currently frozen. Actual blocking of movement,
 * attacks and commands happens in FreezeListener - this class is just the
 * source of truth so any other part of the plugin can check freeze state.
 */
public class FreezeManager {

    private final FStaffCore plugin;
    private final Set<UUID> frozen = ConcurrentHashMap.newKeySet();
    private final Map<UUID, UndoEntry> lastAction = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> frozenBy = new ConcurrentHashMap<>();
    private final Map<String, DisconnectBan> pendingDisconnectBans = new ConcurrentHashMap<>();
    private final Map<UUID, String> pendingByTarget = new ConcurrentHashMap<>();
    private BukkitTask disconnectBanCleanupTask;
    private static final long DISCONNECT_BAN_NOTICE_MILLIS = 60_000L;

    public FreezeManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    /** Inicia la limpieza de avisos que ya no deben poder usarse. */
    public void startDisconnectBanCleanup() {
        disconnectBanCleanupTask = Bukkit.getScheduler().runTaskTimer(plugin,
                this::expireDisconnectBanNotices, 20L * 60L, 20L * 60L);
    }

    /** Detiene la tarea antes de apagar el plugin. */
    public void stopDisconnectBanCleanup() {
        if (disconnectBanCleanupTask != null) {
            disconnectBanCleanupTask.cancel();
            disconnectBanCleanupTask = null;
        }
    }

    public boolean isFrozen(Player player) {
        return frozen.contains(player.getUniqueId());
    }

    /** Revisa una desconexion de un jugador congelado y aplica el modo configurado. */
    public void handleDisconnect(Player target) {
        UUID targetUuid = target.getUniqueId();
        if (!frozen.remove(targetUuid)) {
            frozenBy.remove(targetUuid);
            return;
        }
        UUID freezerUuid = frozenBy.remove(targetUuid);
        if (plugin.isShuttingDown() || !plugin.getConfig().getBoolean("freeze.disconnect-ban.enabled", false)) {
            return;
        }

        String reason = buildDisconnectReason();
        DisconnectBan pending = new DisconnectBan(targetUuid, target.getName(), reason, freezerUuid,
                System.currentTimeMillis());
        if (plugin.getConfig().getBoolean("freeze.disconnect-ban.auto", false)) {
            applyDisconnectBan(pending, "Consola", "CONSOLE");
            notifyStaff(freezerUuid, "freeze.disconnect-ban-auto", target.getName());
            return;
        }

        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String oldToken = pendingByTarget.put(targetUuid, token);
        if (oldToken != null) {
            pendingDisconnectBans.remove(oldToken);
        }
        pendingDisconnectBans.put(token, pending);
        Player freezer = freezerUuid == null ? null : plugin.getServer().getPlayer(freezerUuid);
        if (freezer != null && freezer.hasPermission("fstaffmode.freeze")) {
            Component message = plugin.lang().component(freezer, "freeze.disconnect-ban-click",
                            "player", MiniMessage.miniMessage().escapeTags(target.getName()))
                    .clickEvent(ClickEvent.runCommand("/fs freeze-ban " + token));
            freezer.sendMessage(message);
        } else {
            plugin.getLogger().warning("No se pudo avisar al staff que congelo a "
                    + target.getName() + "; el aviso de baneo quedara activo por 60 segundos.");
        }
    }

    /** Consume un aviso de desconexion y aplica el ban desde el staff que pulso el boton. */
    public boolean confirmDisconnectBan(Player staff, String token) {
        if (!com.freddyold.fstaffcore.util.StaffAuthorization.canExecute(staff, "fstaffmode.freeze")) {
            return false;
        }
        DisconnectBan pending = pendingDisconnectBans.get(token);
        if (pending == null) {
            return false;
        }
        if (System.currentTimeMillis() - pending.createdAt() > DISCONNECT_BAN_NOTICE_MILLIS) {
            expireDisconnectBan(token, pending);
            return false;
        }
        if (pending.freezerUuid() == null || !pending.freezerUuid().equals(staff.getUniqueId())) {
            return false;
        }
        if (!pendingDisconnectBans.remove(token, pending)) {
            return false;
        }
        pendingByTarget.remove(pending.targetUuid(), token);
        applyDisconnectBan(pending, staff.getName(), staff.getUniqueId().toString());
        plugin.lang().send(staff, "freeze.disconnect-ban-applied", "player", pending.targetName());
        return true;
    }

    private void applyDisconnectBan(DisconnectBan pending, String sourceName, String sourceUuid) {
        String runtimeSource = "FStaffCore:" + UUID.randomUUID();
        var ban = Bukkit.getBanList(BanList.Type.NAME).addBan(pending.targetName(), pending.reason(), null, runtimeSource);
        plugin.sanctions().trackBanRuntimeChange("NAME", pending.targetName());
        plugin.storage().logTrackedSanction(true, pending.targetUuid().toString(), pending.targetName(), sourceUuid,
                sourceName, pending.reason(), null, "NAME", pending.targetName().toLowerCase(java.util.Locale.ROOT),
                ban.getCreated() == null ? 0 : ban.getCreated().getTime() / 1000 * 1000, 0, runtimeSource);
        plugin.storage().logAction(sourceUuid, pending.targetUuid().toString(),
                "BAN_FREEZE_DISCONNECT", pending.reason());
        pendingByTarget.remove(pending.targetUuid());
    }

    private void expireDisconnectBanNotices() {
        long now = System.currentTimeMillis();
        for (Map.Entry<String, DisconnectBan> entry : pendingDisconnectBans.entrySet()) {
            if (now - entry.getValue().createdAt() > DISCONNECT_BAN_NOTICE_MILLIS) {
                expireDisconnectBan(entry.getKey(), entry.getValue());
            }
        }
    }

    private void expireDisconnectBan(String token, DisconnectBan pending) {
        if (pendingDisconnectBans.remove(token, pending)) {
            pendingByTarget.remove(pending.targetUuid(), token);
            String freezerUuid = pending.freezerUuid() == null ? "SYSTEM" : pending.freezerUuid().toString();
            plugin.storage().logAction(freezerUuid, pending.targetUuid().toString(),
                    "BAN_FREEZE_DISCONNECT_EXPIRED", "Aviso de baneo vencido");
        }
    }

    private void notifyStaff(UUID staffUuid, String key, String targetName) {
        if (staffUuid == null) {
            return;
        }
        Player staff = plugin.getServer().getPlayer(staffUuid);
        if (staff != null && staff.hasPermission("fstaffmode.freeze")) {
            plugin.lang().send(staff, key, "player", targetName);
        }
    }

    private String buildDisconnectReason() {
        String reason = plugin.getConfig().getString("freeze.disconnect-ban.reason",
                "Desconexion mientras estaba congelado");
        String appeal = plugin.getConfig().getString("freeze.disconnect-ban.appeal",
                "Si fue un error, presenta una apelacion con el staff.");
        String fullReason = reason + " | " + appeal;
        return fullReason.length() > 256 ? fullReason.substring(0, 256) : fullReason;
    }

    /** Who froze this player, if anyone - used by the frozen-player chat channel in "direct" mode. */
    public UUID frozenBy(UUID targetUuid) {
        return frozenBy.get(targetUuid);
    }

    /**
     * Directo, sin confirmacion, tal como se definio: freeze y unfreeze son
     * la unica accion del plugin que no pasa por GUI de confirmacion.
     *
     * A staff member can never freeze another staff member unless the
     * acting staff has server OP - freeze is meant for investigating
     * suspects, not for staff to use on each other, and OP is the one
     * signal this plugin trusts as "above the normal staff hierarchy"
     * without needing its own separate permission node for it.
     */
    public void toggle(Player staff, Player target) {
        if (target.hasPermission("fstaffmode.use") && !staff.isOp()) {
            plugin.lang().send(staff, "freeze.cannot-freeze-staff");
            return;
        }
        if (isFrozen(target)) {
            frozen.remove(target.getUniqueId());
            frozenBy.remove(target.getUniqueId());
            plugin.lang().send(target, "freeze.you-were-unfrozen");
            plugin.lang().send(staff, "freeze.unfroze-target", "player", target.getName());
            playConfiguredSound(staff, target, "freeze.sound-on-unfreeze");
            plugin.watch().notify(staff.getUniqueId(), "descongeló a " + target.getName());
            plugin.freezeScoreboard().hide(target);
            target.removePotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS);
        } else {
            frozen.add(target.getUniqueId());
            frozenBy.put(target.getUniqueId(), staff.getUniqueId());
            plugin.lang().send(target, "freeze.you-were-frozen");
            plugin.lang().send(staff, "freeze.froze-target", "player", target.getName());
            playConfiguredSound(staff, target, "freeze.sound-on-freeze");
            plugin.watch().notify(staff.getUniqueId(), "congeló a " + target.getName());
            captureSnapshot(staff, target);
            plugin.freezeScoreboard().show(target);
            plugin.lang().send(target, "freeze.chat-hint");
            if (plugin.getConfig().getBoolean("freeze.give-blindness", false)) {
                target.addPotionEffect(new org.bukkit.potion.PotionEffect(
                        org.bukkit.potion.PotionEffectType.BLINDNESS, Integer.MAX_VALUE, 0, false, false, false));
            }
        }
        lastAction.put(staff.getUniqueId(), new UndoEntry(target.getUniqueId(), System.currentTimeMillis()));
    }

    /**
     * Reverses the staff member's most recent freeze/unfreeze if it
     * happened within the configured undo window. Since toggle() is its
     * own inverse, undo just calls toggle() again on the same target.
     */
    public boolean undo(Player staff) {
        UndoEntry entry = lastAction.get(staff.getUniqueId());
        if (entry == null) {
            return false;
        }
        long windowMs = plugin.getConfig().getLong("undo.window-seconds", 10) * 1000L;
        if (System.currentTimeMillis() - entry.timestamp() > windowMs) {
            return false;
        }
        Player target = plugin.getServer().getPlayer(entry.targetUuid());
        if (target == null) {
            return false;
        }
        lastAction.remove(staff.getUniqueId());
        toggle(staff, target);
        return true;
    }

    /**
     * Objective record of the moment a target gets frozen: their exact
     * location and a summary of what they were carrying, so the staff
     * member has something factual to point to later - not just their
     * word for what they saw.
     */
    private void captureSnapshot(Player staff, Player target) {
        var loc = target.getLocation();
        String locationText = loc.getWorld().getName() + " " + (int) loc.getX() + "," + (int) loc.getY() + "," + (int) loc.getZ();

        StringBuilder inventoryText = new StringBuilder();
        for (var item : target.getInventory().getContents()) {
            if (item != null && item.getType() != org.bukkit.Material.AIR) {
                inventoryText.append(item.getType()).append(" x").append(item.getAmount()).append("; ");
            }
        }

        plugin.storage().logFreezeSnapshot(staff.getUniqueId().toString(), target.getUniqueId().toString(),
                locationText, inventoryText.toString());
    }

    private void playConfiguredSound(Player staff, Player target, String configPath) {
        String soundName = plugin.getConfig().getString(configPath);
        if (soundName == null || soundName.isBlank()) {
            return;
        }
        try {
            Sound sound = com.freddyold.fstaffcore.util.PaperEffects.sound(soundName);
            staff.playSound(staff.getLocation(), sound, 1f, 1f);
            target.playSound(target.getLocation(), sound, 1f, 1f);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Sonido inválido en config.yml (" + configPath + "): " + soundName);
        }
    }

    private record UndoEntry(UUID targetUuid, long timestamp) {
    }

    public void clearOnQuit(Player player) {
        frozen.remove(player.getUniqueId());
        frozenBy.remove(player.getUniqueId());
    }

    private record DisconnectBan(UUID targetUuid, String targetName, String reason, UUID freezerUuid,
                                long createdAt) {
    }
}
