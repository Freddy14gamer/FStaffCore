package com.freddyold.fstaffcore.ranks;

import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.entity.Player;
import java.util.List;
import java.util.UUID;

/** Separa las operaciones del staff de la inicializacion interna de rangos. */
final class AuthorizedRankProvider implements RankProvider {
    private final RankProvider delegate;
    private final Player actor;
    AuthorizedRankProvider(RankProvider delegate, Player actor) { this.delegate = delegate; this.actor = actor; }
    private void write(Runnable action) { if (StaffAuthorization.canExecute(actor, "fstaffmode.ranks")) action.run(); }
    @Override public String providerName() { return delegate.providerName(); }
    @Override public void createRank(String name, Runnable done) { write(() -> delegate.createRank(name, done)); }
    @Override public void createRank(String name, Runnable done, java.util.function.Consumer<Throwable> failed) {
        if (StaffAuthorization.canExecute(actor, "fstaffmode.ranks")) delegate.createRank(name, done, failed);
        else failed.accept(new IllegalStateException("El staff ya no puede crear rangos."));
    }
    @Override public void deleteRank(String name, Runnable done) { write(() -> delegate.deleteRank(name, done)); }
    @Override public void setPrefix(String name, String prefix, Runnable done) { write(() -> delegate.setPrefix(name, prefix, done)); }
    @Override public void addPermission(String name, String permission, Runnable done) { write(() -> delegate.addPermission(name, permission, done)); }
    @Override public void removePermission(String name, String permission, Runnable done) { write(() -> delegate.removePermission(name, permission, done)); }
    @Override public void setWeight(String name, int weight, Runnable done) { write(() -> delegate.setWeight(name, weight, done)); }
    @Override public void assignPlayerToRank(UUID uuid, String name, String rank, Long duration, Runnable done) { write(() -> delegate.assignPlayerToRank(uuid, name, rank, duration, done)); }
    @Override public void assignPlayerPermission(UUID uuid, String name, String permission, Long duration, Runnable done) { write(() -> delegate.assignPlayerPermission(uuid, name, permission, duration, done)); }
    @Override public List<String> listRankNames() { return delegate.listRankNames(); }
    @Override public List<String> getRankPermissions(String name) { return delegate.getRankPermissions(name); }
    @Override public String getRankPrefix(String name) { return delegate.getRankPrefix(name); }
    @Override public int getRankWeight(String name) { return delegate.getRankWeight(name); }
    @Override public String getPlayerRank(UUID uuid) { return delegate.getPlayerRank(uuid); }
}
