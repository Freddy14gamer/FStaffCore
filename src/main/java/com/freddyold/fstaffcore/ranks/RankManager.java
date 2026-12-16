package com.freddyold.fstaffcore.ranks;

import com.freddyold.fstaffcore.FStaffCore;
import net.luckperms.api.LuckPermsProvider;

import java.util.List;

/**
 * Picks LuckPermsRankProvider if LuckPerms is installed, StandaloneRankProvider
 * otherwise, and exposes whichever one under a single interface. Every
 * other part of the plugin (the rank GUI, commands) talks to RankProvider,
 * never to a specific implementation - so this is the only class that
 * needs to know the detection happened at all.
 *
 * Also seeds a sensible default rank ladder the very first time the
 * plugin ever runs with no ranks configured yet - five tiers going from
 * "just started helping" to "full access", each adding a believable next
 * slice of permissions rather than jumping straight to everything. An
 * admin is always free to edit, rename, reweight, or delete these from
 * the rank GUI afterward; this only fires once, when there's nothing yet.
 */
public class RankManager {

    private final RankProvider provider;
    private final LuckPermsStaffReconciliation luckPermsReconciliation;

    public RankManager(FStaffCore plugin) {
        boolean luckPermsPresent = plugin.getServer().getPluginManager().getPlugin("LuckPerms") != null;
        if (luckPermsPresent) {
            this.provider = new LuckPermsRankProvider(plugin);
            this.luckPermsReconciliation = new LuckPermsStaffReconciliation(plugin);
            plugin.getLogger().fine("LuckPerms detectado: el creador de rangos usará LuckPerms.");
        } else {
            this.provider = new StandaloneRankProvider(plugin);
            this.luckPermsReconciliation = null;
            plugin.getLogger().fine("LuckPerms no encontrado: el creador de rangos usará su sistema independiente.");
        }

        if (shouldSeedDefaults(luckPermsPresent)) {
            seedDefaultRanks(plugin);
        } else {
            provider.whenReady(() -> migrateLegacyGerente(plugin));
        }
    }

    private void migrateLegacyGerente(FStaffCore plugin) {
        var legacy = new java.util.HashSet<>(FStaffPermissions.all(plugin));
        legacy.remove("fstaffmode.history.manage");
        for (String rank : provider.listRankNames()) {
            // Solo corrige la firma exacta del rango que creaban las versiones anteriores.
            if (rank.equalsIgnoreCase("Gerente") && provider.getRankWeight(rank) == 500
                    && provider.getRankPrefix(rank).equals("<gradient:gold:red>[Gerente]</gradient> ")
                    && new java.util.HashSet<>(provider.getRankPermissions(rank)).equals(legacy)) {
                provider.removePermission(rank, "fstaffmode.trainee", () ->
                        plugin.getLogger().info("Se corrigio el permiso trainee del rango Gerente generado por la version anterior."));
            }
        }
    }

    public RankProvider provider() {
        return provider;
    }

    public RankProvider provider(org.bukkit.entity.Player actor) {
        return provider.forActor(actor);
    }

    /** Standalone mode needs to (re)apply the PermissionAttachment on join; LuckPerms handles this itself. */
    public void onPlayerJoin(org.bukkit.entity.Player player) {
        if (provider instanceof StandaloneRankProvider standalone) {
            standalone.refreshPlayer(player.getUniqueId());
        }
    }

    public void onPlayerQuit(org.bukkit.entity.Player player) {
        if (provider instanceof StandaloneRankProvider standalone) {
            standalone.removeAttachment(player);
        }
    }

    public void shutdown() {
        if (luckPermsReconciliation != null) luckPermsReconciliation.shutdown();
        if (provider instanceof StandaloneRankProvider standalone) {
            standalone.stopExpiryTask();
        }
    }

    /**
     * Checked synchronously (never through our own cache, which for
     * LuckPerms is only populated a few ticks later on an async task) to
     * avoid a race where we'd think there are no ranks yet and reseed on
     * every restart even though real ones already exist.
     */
    private boolean shouldSeedDefaults(boolean luckPermsPresent) {
        if (luckPermsPresent) {
            // LuckPerms always has at least "default" - anything beyond
            // that means an admin (or a previous run of this seeding) has
            // already set up real groups.
            return LuckPermsProvider.get().getGroupManager().getLoadedGroups().size() <= 1;
        }
        return provider.listRankNames().isEmpty();
    }

    private void seedDefaultRanks(FStaffCore plugin) {
        List<String> allPermissions = FStaffPermissions.all(plugin).stream()
                .filter(node -> !node.equals("fstaffmode.trainee")).toList();

        List<DefaultRank> defaults = List.of(
                new DefaultRank("Ayudante", "<gray>[Ayudante]</gray> ", 100, List.of(
                        "fstaffmode.use", "fstaffmode.freeze", "fstaffmode.invsee", "fstaffmode.chat")),
                new DefaultRank("Moderador", "<green>[Moderador]</green> ", 200, List.of(
                        "fstaffmode.vanish", "fstaffmode.sanciones", "fstaffmode.notas",
                        "fstaffmode.teleport", "fstaffmode.randomtp", "fstaffmode.clearchat")),
                new DefaultRank("ModeradorSr", "<aqua>[Sr. Moderador]</aqua> ", 300, List.of(
                        "fstaffmode.analyzer", "fstaffmode.esp", "fstaffmode.hidevanished", "fstaffmode.logs")),
                new DefaultRank("Administrador", "<gold>[Admin]</gold> ", 400, List.of(
                        "fstaffmode.supervanish", "fstaffmode.config", "fstaffmode.supervise",
                        "fstaffmode.watch", "fstaffmode.auditlog", "fstaffmode.sanciones.bypass-approval",
                        "fstaffmode.ranks")),
                new DefaultRank("Gerente", "<gradient:gold:red>[Gerente]</gradient> ", 500, allPermissions)
        );

        seedNext(plugin, defaults, 0);
    }

    private void seedNext(FStaffCore plugin, List<DefaultRank> defaults, int index) {
        if (index >= defaults.size()) {
            plugin.getLogger().fine("Rangos por defecto creados: " + defaults.stream().map(DefaultRank::name).toList());
            return;
        }
        DefaultRank def = defaults.get(index);
        provider.createRank(def.name(), () ->
                provider.setPrefix(def.name(), def.prefix(), () ->
                        provider.setWeight(def.name(), def.weight(), () ->
                                addPermissionsSequentially(def.permissions(), 0, def.name(), () -> seedNext(plugin, defaults, index + 1)))));
    }

    private void addPermissionsSequentially(List<String> permissions, int index, String rankName, Runnable onDone) {
        if (index >= permissions.size()) {
            onDone.run();
            return;
        }
        provider.addPermission(rankName, permissions.get(index), () ->
                addPermissionsSequentially(permissions, index + 1, rankName, onDone));
    }

    private record DefaultRank(String name, String prefix, int weight, List<String> permissions) {
    }
}
