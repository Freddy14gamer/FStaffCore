package com.freddyold.fstaffcore.easteregg;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.entity.Player;
import java.util.function.BooleanSupplier;

/** Comprueba la activacion por cuenta e IP antes de mostrar una sorpresa. */
public class EasterEggManager {

    private final FStaffCore plugin;
    private final EasterEggThrottle throttle = new EasterEggThrottle();

    public EasterEggManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    public void tryTrigger(String easterEggId, Player player, Runnable onFirstTrigger) {
        tryTrigger(easterEggId, player, () -> { onFirstTrigger.run(); return true; });
    }

    /** Solo consume la sorpresa cuando el efecto pudo mostrarse de verdad. */
    public void tryTrigger(String easterEggId, Player player, BooleanSupplier onFirstTrigger) {
        if (!StaffAuthorization.sameSession(player) || !throttle.accept(player.getUniqueId(), System.nanoTime())) return;
        String ip = resolveIp(player);
        plugin.storage().claimEasterEggReservation(easterEggId, player.getUniqueId().toString(), ip, claim ->
                EasterEggDelivery.deliver(claim != null, () -> StaffAuthorization.sameSession(player), onFirstTrigger,
                        delivered -> plugin.storage().completeEasterEggClaim(claim, delivered)));
    }

    public void forget(Player player) {
        throttle.forget(player.getUniqueId());
    }

    private String resolveIp(Player player) {
        var address = player.getAddress();
        return address != null && address.getAddress() != null ? address.getAddress().getHostAddress() : "unknown";
    }
}
