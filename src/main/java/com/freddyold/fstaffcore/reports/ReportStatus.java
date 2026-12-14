package com.freddyold.fstaffcore.reports;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import java.util.Locale;

public final class ReportStatus implements CommandExecutor {
    private final FStaffCore plugin;

    public static void help(FStaffCore plugin, Player player) {
        if (!StaffAuthorization.canView(player,"fstaffmode.use")) return;
        plugin.lang().send(player,"tracking.help");
        for (String permission : java.util.List.of("logs","sanciones","config","ranks","diagnostics")) {
            if (StaffAuthorization.canView(player,"fstaffmode."+permission)
                    && (!permission.equals("sanciones") || !player.hasPermission("fstaffmode.trainee"))) {
                plugin.lang().send(player,"tracking.help-"+permission);
            }
        }
    }

    public static void remind(FStaffCore plugin, Player player) {
        if (!StaffAuthorization.canView(player,"fstaffmode.use")) return;
        plugin.storage().reportSummary(summary -> {
            if (summary == null || summary.pending() == 0 ||
                    !StaffAuthorization.canView(player,"fstaffmode.use") ||
                    !plugin.staffMode().isInStaffMode(player)) return;
            var message = plugin.lang().component(player,"tracking.reminder",
                    "count",Integer.toString(summary.pending()));
            player.sendMessage(message.clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/fs reports")));
        });
    }

    public static void notifyOwner(FStaffCore plugin, String owner, int id, boolean resolved) {
        if (owner == null || plugin.isShuttingDown()) return;
        java.util.UUID uuid;
        try { uuid = java.util.UUID.fromString(owner); }
        catch (IllegalArgumentException ignored) { return; }
        Player player = plugin.getServer().getPlayer(uuid);
        if (StaffAuthorization.sameSession(player)) {
            plugin.lang().send(player,resolved ? "tracking.closed" : "tracking.rejected","id",Integer.toString(id));
        }
    }
    public ReportStatus(FStaffCore plugin) { this.plugin = plugin; }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return false;
        int id;
        try {
            id = args.length == 0 ? 0 : Integer.parseInt(args[0].replaceFirst("^#", ""));
            if (args.length > 1 || (args.length == 1 && id <= 0)) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            plugin.lang().send(player,"tracking.usage");
            return true;
        }
        plugin.storage().ownReports(player.getUniqueId().toString(),id,rows -> {
            if (!StaffAuthorization.sameSession(player)) return;
            var lang = plugin.lang();
            if (rows == null) { lang.send(player,"tracking.error"); return; }
            if (rows.isEmpty()) { lang.send(player,"tracking.none"); return; }
            lang.send(player,"tracking.mine");
            for (var row : rows) {
                lang.send(player,"tracking." + row.state().name().toLowerCase(Locale.ROOT),
                        "id",Integer.toString(row.id()),"player",row.target());
            }
        });
        return true;
    }
}
