package com.freddyold.fstaffcore.ranks;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.entity.Player;

/** Aisla la cola de tareas para comprobar esperas sin arrancar un servidor. */
interface RankTasks {
    void main(Runnable action);
    void async(Runnable action);
    void failure(Throwable error);
    void denied(Player actor);

    static RankTasks bukkit(FStaffCore plugin) {
        return new RankTasks() {
            public void main(Runnable action) {
                if (plugin.isEnabled() && !plugin.isShuttingDown()) plugin.getServer().getScheduler().runTask(plugin, action);
            }
            public void async(Runnable action) { plugin.getServer().getScheduler().runTaskAsynchronously(plugin, action); }
            public void failure(Throwable error) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "LuckPerms no pudo guardar el cambio de rango.", error);
            }
            public void denied(Player actor) { if (actor.isOnline()) plugin.lang().send(actor, "general.no-permission"); }
        };
    }
}
