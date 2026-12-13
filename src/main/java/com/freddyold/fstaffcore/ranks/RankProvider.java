package com.freddyold.fstaffcore.ranks;

import java.util.List;
import java.util.UUID;

/**
 * Everything the rank GUI needs, regardless of which backend is actually
 * doing the work. RankManager picks the implementation at startup:
 * LuckPermsRankProvider if LuckPerms is installed, StandaloneRankProvider
 * otherwise. The GUI never knows or cares which one it's talking to.
 */
public interface RankProvider {
    default RankProvider forActor(org.bukkit.entity.Player actor) {
        return new AuthorizedRankProvider(this, actor);
    }
    default void whenReady(Runnable action) { action.run(); }

    /** Shown in the GUI so an admin knows which backend is active. */
    String providerName();

    void createRank(String name, Runnable onComplete);

    /** El menu necesita saber si fallo el guardado para no quedarse esperando. */
    default void createRank(String name, Runnable onComplete, java.util.function.Consumer<Throwable> onFailure) {
        try { createRank(name, onComplete); }
        catch (RuntimeException error) { onFailure.accept(error); }
    }

    void deleteRank(String name, Runnable onComplete);

    void setPrefix(String rankName, String prefix, Runnable onComplete);

    void addPermission(String rankName, String permission, Runnable onComplete);

    void removePermission(String rankName, String permission, Runnable onComplete);

    List<String> listRankNames();

    List<String> getRankPermissions(String rankName);

    String getRankPrefix(String rankName);

    /** durationMillisOrNull == null means a permanent assignment. */
    void assignPlayerToRank(UUID playerUuid, String playerName, String rankName, Long durationMillisOrNull, Runnable onComplete);

    /** A one-off permission for a single player, independent of any rank. */
    void assignPlayerPermission(UUID playerUuid, String playerName, String permission, Long durationMillisOrNull, Runnable onComplete);

    void setWeight(String rankName, int weight, Runnable onComplete);

    /** Higher weight = higher in the hierarchy. 0 if unset. */
    int getRankWeight(String rankName);

    /** The rank this plugin last assigned to this player, or null if none/unknown. */
    String getPlayerRank(UUID playerUuid);

    /** Every rank this provider knows about, highest weight first - the natural promotion ladder order. */
    default List<String> listRankNamesByWeight() {
        return listRankNames().stream()
                .sorted(java.util.Comparator.<String>comparingInt(this::getRankWeight).reversed()
                        .thenComparing(String.CASE_INSENSITIVE_ORDER).thenComparing(java.util.Comparator.naturalOrder()))
                .toList();
    }

    /** The next rank up from the given one - the smallest weight that's still greater than the current one - or null if already at the top (or unknown). */
    default String getNextRank(String currentRankName) {
        int currentWeight = currentRankName == null ? Integer.MIN_VALUE : getRankWeight(currentRankName);
        return listRankNames().stream()
                .filter(name -> getRankWeight(name) > currentWeight)
                .min((a, b) -> Integer.compare(getRankWeight(a), getRankWeight(b)))
                .orElse(null);
    }

    /** The rank one step down from the given one - the highest weight that's still lower than current - or null if already at the bottom (or unknown). */
    default String getPreviousRank(String currentRankName) {
        int currentWeight = currentRankName == null ? Integer.MAX_VALUE : getRankWeight(currentRankName);
        return listRankNames().stream()
                .filter(name -> getRankWeight(name) < currentWeight)
                .max((a, b) -> Integer.compare(getRankWeight(a), getRankWeight(b)))
                .orElse(null);
    }
}
