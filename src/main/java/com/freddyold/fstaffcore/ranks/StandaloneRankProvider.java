package com.freddyold.fstaffcore.ranks;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rank/permission system used when LuckPerms isn't installed. Ranks and
 * assignments live in ranks.yml; enforcement uses Bukkit's own
 * PermissionAttachment API (the same mechanism simple permission plugins
 * use) - so granted permissions genuinely work with player.hasPermission(),
 * not just inside this plugin's own checks.
 */
public class StandaloneRankProvider implements RankProvider {

    private static final long PERMANENT = -1L;

    private final FStaffCore plugin;
    private final File file;
    private final Map<String, Rank> ranks = new ConcurrentHashMap<>();
    private final Map<UUID, PlayerRankAssignment> playerRanks = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, Long>> playerPermissions = new ConcurrentHashMap<>();
    private final Map<UUID, PermissionAttachment> attachments = new ConcurrentHashMap<>();
    private BukkitTask expiryTask;

    public StandaloneRankProvider(FStaffCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "ranks.yml");
        load();
        startExpiryTask();
    }

    @Override
    public String providerName() {
        return "Independiente (sin LuckPerms)";
    }

    @Override
    public void createRank(String name, Runnable onComplete) {
        Rank previous = ranks.putIfAbsent(name, new Rank(name, "<gray>[" + name + "]</gray>"));
        saveWithRollback(() -> { if (previous == null) ranks.remove(name); });
        if (onComplete != null) {
            onComplete.run();
        }
    }

    @Override
    public void deleteRank(String name, Runnable onComplete) {
        Rank previous = ranks.remove(name);
        var assignments = new java.util.HashMap<UUID, PlayerRankAssignment>();
        playerRanks.forEach((uuid, assignment) -> { if (assignment.rankName().equals(name)) assignments.put(uuid, assignment); });
        playerRanks.entrySet().removeIf(entry -> entry.getValue().rankName().equals(name));
        saveWithRollback(() -> { if (previous != null) ranks.put(name, previous); playerRanks.putAll(assignments); });
        refreshAllOnline();
        if (onComplete != null) {
            onComplete.run();
        }
    }

    @Override
    public void setPrefix(String rankName, String prefix, Runnable onComplete) {
        Rank rank = ranks.get(rankName);
        if (rank != null) {
            String previous = rank.prefix();
            rank.prefix(prefix);
            saveWithRollback(() -> rank.prefix(previous));
        }
        if (onComplete != null) {
            onComplete.run();
        }
    }

    @Override
    public void addPermission(String rankName, String permission, Runnable onComplete) {
        Rank rank = ranks.get(rankName);
        if (rank != null) {
            boolean previous = rank.permissions().contains(permission);
            rank.addPermission(permission);
            saveWithRollback(() -> { if (!previous) rank.removePermission(permission); });
            refreshAllOnline();
        }
        if (onComplete != null) {
            onComplete.run();
        }
    }

    @Override
    public void removePermission(String rankName, String permission, Runnable onComplete) {
        Rank rank = ranks.get(rankName);
        if (rank != null) {
            boolean previous = rank.permissions().contains(permission);
            rank.removePermission(permission);
            saveWithRollback(() -> { if (previous) rank.addPermission(permission); });
            refreshAllOnline();
        }
        if (onComplete != null) {
            onComplete.run();
        }
    }

    @Override
    public List<String> listRankNames() {
        return List.copyOf(ranks.keySet());
    }

    @Override
    public List<String> getRankPermissions(String rankName) {
        Rank rank = ranks.get(rankName);
        return rank == null ? List.of() : List.copyOf(rank.permissions());
    }

    @Override
    public String getRankPrefix(String rankName) {
        Rank rank = ranks.get(rankName);
        return rank == null ? "" : rank.prefix();
    }

    @Override
    public void setWeight(String rankName, int weight, Runnable onComplete) {
        Rank rank = ranks.get(rankName);
        if (rank != null) {
            int previous = rank.weight();
            rank.weight(weight);
            saveWithRollback(() -> rank.weight(previous));
        }
        if (onComplete != null) {
            onComplete.run();
        }
    }

    @Override
    public int getRankWeight(String rankName) {
        Rank rank = ranks.get(rankName);
        return rank == null ? 0 : rank.weight();
    }

    @Override
    public String getPlayerRank(UUID playerUuid) {
        PlayerRankAssignment assignment = playerRanks.get(playerUuid);
        return assignment != null && !assignment.isExpired() ? assignment.rankName() : null;
    }

    @Override
    public void assignPlayerToRank(UUID playerUuid, String playerName, String rankName, Long durationMillisOrNull, Runnable onComplete) {
        if (!ranks.containsKey(rankName)) {
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }
        Long expiresAt = durationMillisOrNull == null ? null : System.currentTimeMillis() + durationMillisOrNull;
        PlayerRankAssignment previous = playerRanks.put(playerUuid, new PlayerRankAssignment(rankName, expiresAt));
        saveWithRollback(() -> { if (previous == null) playerRanks.remove(playerUuid); else playerRanks.put(playerUuid, previous); });
        refreshPlayer(playerUuid);
        if (onComplete != null) {
            onComplete.run();
        }
    }

    @Override
    public void assignPlayerPermission(UUID playerUuid, String playerName, String permission, Long durationMillisOrNull, Runnable onComplete) {
        long expiresAt = durationMillisOrNull == null ? PERMANENT : System.currentTimeMillis() + durationMillisOrNull;
        var permissions = playerPermissions.computeIfAbsent(playerUuid, id -> new ConcurrentHashMap<>());
        Long previous = permissions.put(permission, expiresAt);
        saveWithRollback(() -> { if (previous == null) permissions.remove(permission); else permissions.put(permission, previous); });
        refreshPlayer(playerUuid);
        if (onComplete != null) {
            onComplete.run();
        }
    }

    /** Rebuilds one player's PermissionAttachment from their rank + individual permissions. */
    public void refreshPlayer(UUID playerUuid) {
        Player player = plugin.getServer().getPlayer(playerUuid);
        if (player == null) {
            return;
        }
        PermissionAttachment attachment = attachments.computeIfAbsent(playerUuid, id -> player.addAttachment(plugin));
        attachment.getPermissions().keySet().forEach(perm -> attachment.unsetPermission(perm));

        PlayerRankAssignment assignment = playerRanks.get(playerUuid);
        if (assignment != null && !assignment.isExpired()) {
            Rank rank = ranks.get(assignment.rankName());
            if (rank != null) {
                rank.permissions().forEach(perm -> attachment.setPermission(perm, true));
            }
        }

        Map<String, Long> individual = playerPermissions.get(playerUuid);
        if (individual != null) {
            individual.forEach((perm, expiresAt) -> {
                if (expiresAt == PERMANENT || System.currentTimeMillis() < expiresAt) {
                    attachment.setPermission(perm, true);
                }
            });
        }
    }

    private void refreshAllOnline() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            refreshPlayer(player.getUniqueId());
        }
    }

    public void removeAttachment(Player player) {
        PermissionAttachment attachment = attachments.remove(player.getUniqueId());
        if (attachment != null) {
            player.removeAttachment(attachment);
        }
    }

    /** Every minute, drop expired rank assignments and individual permissions. */
    private void startExpiryTask() {
        expiryTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            boolean changed = false;
            for (var entry : playerRanks.entrySet()) {
                if (entry.getValue().isExpired()) {
                    playerRanks.remove(entry.getKey());
                    changed = true;
                    refreshPlayer(entry.getKey());
                }
            }
            for (var playerEntry : playerPermissions.entrySet()) {
                var perms = playerEntry.getValue();
                boolean playerChanged = perms.entrySet().removeIf(permEntry ->
                        permEntry.getValue() != PERMANENT && System.currentTimeMillis() >= permEntry.getValue());
                if (playerChanged) {
                    changed = true;
                    refreshPlayer(playerEntry.getKey());
                }
            }
            if (changed) {
                save();
            }
        }, 20L * 60L, 20L * 60L);
    }

    public void stopExpiryTask() {
        if (expiryTask != null) {
            expiryTask.cancel();
        }
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try { yaml.load(file); }
        catch (java.io.IOException | org.bukkit.configuration.InvalidConfigurationException error) {
            throw new IllegalStateException("No se pudo leer ranks.yml. Se conserva el archivo original.", error);
        }

        var ranksSection = yaml.getConfigurationSection("ranks");
        if (ranksSection != null) {
            for (String rankName : ranksSection.getKeys(false)) {
                String prefix = ranksSection.getString(rankName + ".prefix", "");
                Rank rank = new Rank(rankName, prefix);
                rank.weight(ranksSection.getInt(rankName + ".weight", 0));
                ranksSection.getStringList(rankName + ".permissions").forEach(rank::addPermission);
                ranks.put(rankName, rank);
            }
        }

        var assignmentsSection = yaml.getConfigurationSection("player-ranks");
        if (assignmentsSection != null) {
            for (String uuidStr : assignmentsSection.getKeys(false)) {
                String rankName = assignmentsSection.getString(uuidStr + ".rank");
                long expiresAt = assignmentsSection.getLong(uuidStr + ".expires-at", -1);
                Long expiry = expiresAt == -1 ? null : expiresAt;
                playerRanks.put(UUID.fromString(uuidStr), new PlayerRankAssignment(rankName, expiry));
            }
        }

        var permsSection = yaml.getConfigurationSection("player-permissions");
        if (permsSection != null) {
            for (String uuidStr : permsSection.getKeys(false)) {
                Map<String, Long> perms = new ConcurrentHashMap<>(RankFiles.readPermissions(yaml, "player-permissions." + uuidStr));
                playerPermissions.put(UUID.fromString(uuidStr), perms);
            }
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Rank rank : ranks.values()) {
            yaml.set("ranks." + rank.name() + ".prefix", rank.prefix());
            yaml.set("ranks." + rank.name() + ".weight", rank.weight());
            yaml.set("ranks." + rank.name() + ".permissions", new ArrayList<>(rank.permissions()));
        }
        for (var entry : playerRanks.entrySet()) {
            yaml.set("player-ranks." + entry.getKey() + ".rank", entry.getValue().rankName());
            yaml.set("player-ranks." + entry.getKey() + ".expires-at",
                    entry.getValue().expiresAtMillis() == null ? -1 : entry.getValue().expiresAtMillis());
        }
        for (var entry : playerPermissions.entrySet()) {
            RankFiles.writePermissions(yaml, "player-permissions." + entry.getKey(), entry.getValue());
        }
        try {
            RankFiles.save(file.toPath(), yaml);
        } catch (java.io.IOException e) {
            plugin.getLogger().warning("No se pudo guardar ranks.yml: " + e.getClass().getSimpleName());
            throw new IllegalStateException("No se pudo guardar ranks.yml.", e);
        }
    }

    private void saveWithRollback(Runnable rollback) {
        try { save(); }
        catch (RuntimeException error) { rollback.run(); throw error; }
    }
}
