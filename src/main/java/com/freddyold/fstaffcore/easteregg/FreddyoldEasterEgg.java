package com.freddyold.fstaffcore.easteregg;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import net.kyori.adventure.title.Title;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.List;

/** Detalles privados de agradecimiento, sin ventajas ni cambios de permisos. */
public final class FreddyoldEasterEgg {
    public static final String ID = "freddyold";
    public static final String JOIN_ID = "freddyold_private_join";

    private FreddyoldEasterEgg() { }

    public static void apply(FStaffCore plugin, Player player) {
        applyIfEnabled(plugin, player);
    }

    public static boolean applyIfEnabled(FStaffCore plugin, Player player) {
        return present(plugin, player, EasterEggPlan.mention(plugin.getConfig()), "easteregg.cosmetics.mention", "EASTER_EGG_FREDDYOLD");
    }

    public static void welcome(FStaffCore plugin, Player player) {
        welcomeIfEnabled(plugin, player);
    }

    public static boolean welcomeIfEnabled(FStaffCore plugin, Player player) {
        return present(plugin, player, EasterEggPlan.join(plugin.getConfig(), player.getName()), "easteregg.cosmetics.join", "EASTER_EGG_FREDDYOLD_JOIN");
    }

    public static boolean secretIfEnabled(FStaffCore plugin, Player player, EasterEggPlan.Secret secret) {
        if (secret == null) return false;
        return present(plugin, player, EasterEggPlan.secretEffects(plugin.getConfig()),
                "easteregg.cosmetics.secrets." + secret.name().toLowerCase(java.util.Locale.ROOT),
                "EASTER_EGG_FREDDYOLD_" + secret.name());
    }

    /** El distintivo solo se muestra en el panel personal de su propietario. */
    public static List<String> profileLore(FStaffCore plugin, Player player) {
        if (!EasterEggPlan.profileEnabled(plugin.getConfig(), player.getName())) return List.of();
        return plugin.lang().lines(player, "easteregg.cosmetics.profile-lore");
    }

    private static boolean present(FStaffCore plugin, Player player, List<EasterEggPlan.Effect> effects, String path, String audit) {
        if (!StaffAuthorization.sameSession(player) || effects.isEmpty()) return false;
        boolean presented = EasterEggDelivery.present(effects, effect -> switch (effect) {
                case MESSAGE -> { player.sendMessage(plugin.lang().component(player, path + ".message")); yield true; }
                case ACTIONBAR -> { player.sendActionBar(plugin.lang().component(player, path + ".actionbar")); yield true; }
                case TITLE -> { player.showTitle(Title.title(plugin.lang().component(player, path + ".title"),
                        plugin.lang().component(player, path + ".subtitle"),
                        Title.Times.times(Duration.ofMillis(250), Duration.ofSeconds(2), Duration.ofMillis(350)))); yield true; }
                case SOUND -> playSound(plugin, player);
                case PARTICLES -> privateConfetti(plugin, player);
                case CONSOLE_NOTE -> { plugin.getServer().getConsoleSender().sendMessage(
                        plugin.lang().component(player, path + ".console", "player", player.getName())); yield true; }
            }, error -> plugin.getLogger().warning("No se pudo terminar una sorpresa privada: " + error.getClass().getSimpleName()));
        if (presented) {
            try { plugin.storage().logAction("SYSTEM", player.getUniqueId().toString(), audit, null); }
            catch (RuntimeException error) { plugin.getLogger().warning("No se pudo registrar una sorpresa ya mostrada."); }
        }
        return presented;
    }

    private static boolean playSound(FStaffCore plugin, Player player) {
        String soundName = plugin.getConfig().getString("easter-egg.freddyold-sound", "BLOCK_NOTE_BLOCK_PLING");
        try {
            player.playSound(player.getLocation(), com.freddyold.fstaffcore.util.PaperEffects.sound(soundName), 0.35f, 1.2f);
            return true;
        } catch (IllegalArgumentException exception) {
            plugin.getLogger().warning("Sonido invalido en easter-egg.freddyold-sound: " + soundName);
            return false;
        }
    }

    /** Una sola rafaga a los pies, sin entidades ni efectos para otros jugadores. */
    private static boolean privateConfetti(FStaffCore plugin, Player player) {
        String particleName = plugin.getConfig().getString("easter-egg.freddyold-particle", "TOTEM");
        Particle particle;
        try {
            particle = com.freddyold.fstaffcore.util.PaperEffects.particle(particleName);
            if (particle.getDataType() != Void.class) return false;
        } catch (IllegalArgumentException exception) {
            return false;
        }
        player.spawnParticle(particle, player.getLocation().add(0, 0.15, 0), 12, 0.3, 0.1, 0.3, 0.01);
        return true;
    }
}
