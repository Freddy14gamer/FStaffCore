package com.freddyold.fstaffcore.sanctions;

import com.freddyold.fstaffcore.FStaffCore;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** Player-facing presentation. All reasons passed here must be public. */
final class SanctionScreen {
    private static final DateTimeFormatter EXPIRY=DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm 'UTC'",Locale.ROOT)
            .withZone(ZoneOffset.UTC);

    private SanctionScreen() { }

    static Component kick(FStaffCore plugin, Player player, String publicReason) {
        String key = plugin.lang().hasCustomText(player,"suite.kick-message") ? "suite.kick-message" : "sanction-screen.kick";
        return plugin.lang().component(player, key, "reason", visibleReason(plugin, player, publicReason));
    }

    static Component ban(FStaffCore plugin, Player player, String publicReason, Date expiry) {
        String key = plugin.lang().hasCustomText(player,"suite.ban-message") ? "suite.ban-message"
                : expiry==null ? "sanction-screen.ban-permanent" : "sanction-screen.ban-temporary";
        return plugin.lang().component(player, key, "reason", visibleReason(plugin, player, publicReason),
                "expiry", expiry == null ? "" : EXPIRY.format(expiry.toInstant()),
                "remaining", expiry == null ? "" : remaining(expiry.getTime(), System.currentTimeMillis()));
    }

    /** A disconnect screen is static; recompute on each fresh render. Round up seconds. */
    static String remaining(long expiresAt, long now) {
        if (expiresAt<=now) return "0s";
        long millis=expiresAt-now;
        long seconds=millis/1000 + (millis%1000==0 ? 0 : 1);
        long days=seconds/86400, hours=seconds/3600%24, minutes=seconds/60%60;
        if (days>0) return days+"d "+hours+"h "+minutes+"m";
        if (hours>0) return hours+"h "+minutes+"m "+seconds%60+"s";
        if (minutes>0) return minutes+"m "+seconds%60+"s";
        return seconds+"s";
    }

    private static String visibleReason(FStaffCore plugin, Player player, String reason) {
        return reason == null || reason.isBlank() || reason.equals("FStaffCore")
                ? plugin.lang().text(player, "sanction-screen.reason-unspecified")
                : reason;
    }
}
