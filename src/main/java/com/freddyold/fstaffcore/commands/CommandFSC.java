package com.freddyold.fstaffcore.commands;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Staff communication commands: private staff chat, broadcast alerts, and
 * informal notes about a player. Each subcommand checks its own permission
 * node rather than one blanket permission for the whole command, since
 * "chat", "alerta" and "notas" are meant to be grantable separately.
 */
public class CommandFSC implements CommandExecutor, TabCompleter {

    private final FStaffCore plugin;

    public CommandFSC(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Este comando solo puede usarse en el juego.");
            return true;
        }

        if (args.length == 0) {
            return handleToggle(player);
        }

        switch (args[0].toLowerCase()) {
            case "alerta" -> handleAlert(player, args);
            case "nota" -> handleNote(player, args);
            case "notas" -> handleListNotes(player, args);
            default -> plugin.lang().send(player, "general.unknown-subcommand");
        }
        return true;
    }

    private boolean handleToggle(Player player) {
        if (!player.hasPermission("fstaffmode.chat")) {
            plugin.lang().send(player, "general.no-permission");
            return true;
        }
        boolean nowOn = plugin.staffChat().toggle(player);
        plugin.lang().send(player, nowOn ? "staffchat.toggled-on" : "staffchat.toggled-off");
        return true;
    }

    private void handleAlert(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.alerta")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.lang().send(player, "chat-feedback.usage", "command", "/fsc alerta <mensaje>");
            return;
        }
        String message = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        broadcastAlert(player, message);
    }

    private void handleNote(Player player, String[] args) {
        if (!com.freddyold.fstaffcore.util.StaffAuthorization.canExecute(player, "fstaffmode.notas")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 3) {
            plugin.lang().send(player, "chat-feedback.usage", "command", "/fsc nota <jugador> <texto>");
            return;
        }
        OfflinePlayer target = resolveTarget(args[1]);
        String note = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        plugin.storage().logNote(player.getUniqueId().toString(), target.getUniqueId().toString(), note);
        plugin.lang().send(player, "notes.saved", "player", args[1]);
    }

    private void handleListNotes(Player player, String[] args) {
        if (!player.hasPermission("fstaffmode.notas")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.lang().send(player, "chat-feedback.usage", "command", "/fsc notas <jugador>");
            return;
        }
        OfflinePlayer target = resolveTarget(args[1]);
        plugin.supervision().sendNotes(player, target.getUniqueId());
    }

    /** Notes can be about offline players too, so this resolves by name without requiring them online. */
    private OfflinePlayer resolveTarget(String name) {
        Player online = plugin.getServer().getPlayerExact(name);
        return online != null ? online : plugin.getServer().getOfflinePlayer(name);
    }

    private void broadcastAlert(Player sender, String message) {
        for (var uuid : plugin.staffMode().getActiveSessions().keySet()) {
            Player staff = plugin.getServer().getPlayer(uuid);
            if (staff != null) {
                plugin.lang().send(staff, "staffchat.alert", "player", sender.getName(), "message", message);
                staff.playSound(staff.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.5f, 1.4f);
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("alerta", "nota", "notas");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("nota") || args[0].equalsIgnoreCase("notas"))) {
            return plugin.getServer().getOnlinePlayers().stream().map(Player::getName).toList();
        }
        return new ArrayList<>();
    }
}
