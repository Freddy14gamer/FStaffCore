package com.freddyold.fstaffcore.staff;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Private UI preferences. All calls belong on the server thread. */
public final class StaffPreferences {
    public enum Disconnect { INHERIT, REVIEW, MANUAL, AUTO }

    private static final String USE = "fstaffmode.use";
    private static final String FREEZE = "fstaffmode.freeze";
    private static final String SANCTIONS = "fstaffmode.sanciones";
    private static final String AUTO = "fstaffmode.freeze.autoban";
    private static final String DISCONNECT_CONFIG = "freeze.disconnect-ban.";
    private static final int MAX_FILE_BYTES = 8192;
    private static final Values DEFAULTS = new Values(null, Disconnect.INHERIT);

    private final FStaffCore plugin;
    private final Path directory;
    private final Map<UUID, Session> online = new HashMap<>();
    // Do not reload a record whose deletion failed, even if staff access returns.
    private final Set<UUID> pendingDeletes = new HashSet<>();
    private BukkitTask poll;

    public StaffPreferences(FStaffCore plugin) {
        this.plugin = plugin;
        this.directory = plugin.getDataFolder().toPath().resolve("staff-preferences");
    }

    public void start() {
        if (poll != null) return;
        poll = plugin.getServer().getScheduler().runTaskTimer(plugin, this::refreshOnline, 20L, 20L);
        refreshOnline();
    }

    public void stop() {
        if (poll != null) {
            poll.cancel();
            poll = null;
        }
        online.keySet().forEach(plugin.lang()::clearPlayerLanguage);
        online.clear();
        retryDeletes();
    }

    public void onJoin(Player player) {
        reconcile(player);
    }

    public void onQuit(Player player) {
        UUID id = player.getUniqueId();
        Session state = online.get(id);
        if (state == null || state.player() != player) return;
        // Some server implementations still expose this session during the quit event.
        if (StaffAuthorization.sameSession(player)) reconcile(player);
        online.remove(id);
        plugin.lang().clearPlayerLanguage(id);
    }

    public Disconnect disconnect(Player player) {
        if (!StaffAuthorization.sameSession(player)) return Disconnect.INHERIT;
        reconcile(player);
        Session state = online.get(player.getUniqueId());
        return state == null ? Disconnect.INHERIT : state.values().disconnect();
    }

    public boolean setDisconnect(Player player, Disconnect mode) {
        if (!StaffAuthorization.sameSession(player)) return false;
        reconcile(player);
        if (mode == null || !StaffAuthorization.canView(player, USE)
                || !StaffAuthorization.canExecute(player, FREEZE)
                || (mode == Disconnect.AUTO && !canAuto(player))) return false;
        Session current = online.get(player.getUniqueId());
        return save(player, new Values(current.values().language(), mode));
    }

    /** Pass null, inherit or default to choose the server language. */
    public boolean setLanguage(Player player, String choice) {
        if (!StaffAuthorization.sameSession(player)) return false;
        reconcile(player);
        if (!StaffAuthorization.canView(player, USE)) return false;
        String code = choice == null ? null : choice.trim().toLowerCase(Locale.ROOT);
        if ("inherit".equals(code) || "default".equals(code)) code = null;
        if (code != null && !plugin.lang().availableLanguages().contains(code)) return false;
        Session current = online.get(player.getUniqueId());
        return save(player, new Values(code, current.values().disconnect()));
    }

    /** Recheck the owner's ceiling and the connected staff member's current authorization. */
    public boolean canAuto(Player player) {
        return hasAutoPermissions(player)
                && plugin.getConfig().getBoolean(DISCONNECT_CONFIG + "enabled", false)
                && (plugin.getConfig().getBoolean(DISCONNECT_CONFIG + "auto", false)
                || plugin.getConfig().getBoolean(DISCONNECT_CONFIG + "allow-personal-auto", false));
    }

    private static boolean hasAutoPermissions(Player player) {
        return StaffAuthorization.canView(player, USE)
                && StaffAuthorization.canExecute(player, FREEZE)
                && StaffAuthorization.canExecute(player, SANCTIONS)
                && StaffAuthorization.canExecute(player, AUTO);
    }

    public void reconcile(Player player) {
        if (!StaffAuthorization.sameSession(player)) return;
        UUID id = player.getUniqueId();
        Session previous = online.get(id);
        boolean same = previous != null && previous.player() == player;
        if (!player.hasPermission(USE)) {
            if (!same || previous.hasAccess()) revoke(id);
            online.put(id, new Session(player, false, DEFAULTS));
            return;
        }

        Values loaded = same && previous.hasAccess() ? previous.values() : read(id);
        Disconnect authorized = loaded.disconnect();
        // Losing the privilege is not the same as choosing the legacy global action.
        // Keep safer explicit modes, and never turn revoked AUTO into inherited AUTO.
        if (authorized == Disconnect.AUTO && !hasAutoPermissions(player)) {
            authorized = Disconnect.REVIEW;
        }
        Values current = new Values(loaded.language(), authorized);
        if (loaded.disconnect() != authorized && !writeOrReport(id, current)) {
            // Never resurrect a previously invalid AUTO choice after a failed downgrade.
            deleteOrQueue(id);
        }
        online.put(id, new Session(player, true, current));
        applyLanguage(player, current.language());
    }

    public void revoke(UUID id) {
        if (id == null) return;
        online.remove(id);
        plugin.lang().clearPlayerLanguage(id);
        deleteOrQueue(id);
    }

    private void refreshOnline() {
        retryDeletes();
        plugin.getServer().getOnlinePlayers().forEach(this::reconcile);
    }

    private boolean save(Player player, Values values) {
        UUID id = player.getUniqueId();
        if (!writeOrReport(id, values)) return false;
        pendingDeletes.remove(id);
        online.put(id, new Session(player, true, values));
        applyLanguage(player, values.language());
        return true;
    }

    private void applyLanguage(Player player, String code) {
        if (code != null && plugin.lang().availableLanguages().contains(code)) {
            plugin.lang().setPlayerLanguage(player, code);
        } else {
            plugin.lang().clearPlayerLanguage(player.getUniqueId());
        }
    }

    private Path file(UUID id) {
        return directory.resolve(id + ".yml");
    }

    private Values read(UUID id) {
        Path file = file(id);
        if (pendingDeletes.contains(id) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return DEFAULTS;
        try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes(MAX_FILE_BYTES + 1);
            if (bytes.length > MAX_FILE_BYTES) return DEFAULTS;
            var yaml = new YamlConfiguration();
            yaml.loadFromString(new String(bytes, StandardCharsets.UTF_8));
            if (yaml.getInt("format", -1) != 1) return DEFAULTS;
            String language = yaml.isString("language") ? yaml.getString("language") : null;
            if (language != null && !plugin.lang().availableLanguages().contains(language)) language = null;
            String mode = yaml.isString("disconnect") ? yaml.getString("disconnect") : Disconnect.INHERIT.name();
            Disconnect disconnect;
            try {
                disconnect = Disconnect.valueOf(mode);
            } catch (IllegalArgumentException invalid) {
                disconnect = Disconnect.INHERIT;
            }
            return new Values(language, disconnect);
        } catch (IOException | InvalidConfigurationException | RuntimeException invalid) {
            plugin.getLogger().warning("No se pudieron leer unas preferencias del staff; se usan los valores predeterminados.");
            return DEFAULTS;
        }
    }

    private boolean writeOrReport(UUID id, Values values) {
        try {
            if (DEFAULTS.equals(values)) {
                Files.deleteIfExists(file(id));
                return true;
            }
            Files.createDirectories(directory);
            var yaml = new YamlConfiguration();
            yaml.set("format", 1);
            if (values.language() != null) yaml.set("language", values.language());
            if (values.disconnect() != Disconnect.INHERIT) yaml.set("disconnect", values.disconnect().name());

            Path temp = Files.createTempFile(directory, "staff-preferences-", ".tmp");
            try {
                Files.writeString(temp, yaml.saveToString(), StandardCharsets.UTF_8);
                try (FileChannel output = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                    output.force(true);
                }
                Files.move(temp, file(id), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
            return true;
        } catch (IOException | SecurityException error) {
            plugin.getLogger().warning("No se pudieron guardar unas preferencias del staff.");
            return false;
        }
    }

    private void deleteOrQueue(UUID id) {
        try {
            Files.deleteIfExists(file(id));
            pendingDeletes.remove(id);
        } catch (IOException | SecurityException error) {
            if (pendingDeletes.add(id)) {
                plugin.getLogger().warning("No se pudieron borrar unas preferencias del staff revocadas; se reintentará.");
            }
        }
    }

    private void retryDeletes() {
        for (UUID id : Set.copyOf(pendingDeletes)) deleteOrQueue(id);
    }

    private record Values(String language, Disconnect disconnect) { }
    private record Session(Player player, boolean hasAccess, Values values) { }
}
