package com.freddyold.fstaffcore.commands;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.gui.SanctionsGUI;
import com.freddyold.fstaffcore.sanctions.PendingSanction;
import com.freddyold.fstaffcore.sanctions.SanctionType;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * One executor registered under nine command names (fban, ftempban,
 * fbanip, ftempbanip, fmute, ftempmute, fkick, funban, funmute) - a quick
 * one-liner alternative to the /fs sanciones GUI, for staff who already
 * know exactly what they want to do. Every apply-a-sanction branch here
 * builds a draft and hands it to SanctionManager.confirm()/direct* methods,
 * the same code the GUI uses - this class only parses arguments.
 */
public class CommandDirectSanctions implements CommandExecutor, TabCompleter {

    private final FStaffCore plugin;

    public CommandDirectSanctions(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player staff)) {
            sender.sendMessage("Este comando solo puede usarse en el juego.");
            return true;
        }
        if (!staff.hasPermission("fstaffmode.sanciones")) {
            plugin.lang().send(staff, "general.no-permission");
            return true;
        }
        if (args.length < 1) {
            plugin.lang().send(staff, "chat-feedback.usage", "command", "/" + label + " <jugador> …");
            return true;
        }

        if (args.length == 1 && openGuiFlow(staff, label, args[0])) {
            return true;
        }

        switch (label.toLowerCase()) {
            case "fban" -> handleBan(staff, args, null);
            case "ftempban" -> handleTimedBan(staff, args);
            case "fbanip" -> handleBanIp(staff, args, null);
            case "ftempbanip" -> handleTimedBanIp(staff, args);
            case "fmute" -> handleMute(staff, args, null);
            case "ftempmute" -> handleTimedMute(staff, args);
            case "fkick" -> handleKick(staff, args);
            case "funban" -> handleUnban(staff, args);
            case "funmute" -> handleUnmute(staff, args);
        }
        return true;
    }

    /** Abre el flujo visual cuando el comando se usa como acceso rapido. */
    private boolean openGuiFlow(Player staff, String label, String targetName) {
        String command = label.toLowerCase();
        if (!command.equals("fban") && !command.equals("fmute") && !command.equals("fbanip")) {
            return false;
        }
        OfflinePlayer target = resolve(targetName);
        PendingSanction draft = plugin.sanctions().startDraft(staff, target, targetName);
        if (command.equals("fbanip")) {
            Player online = plugin.getServer().getPlayerExact(targetName);
            if (online == null || online.getAddress() == null || online.getAddress().getAddress() == null) {
                plugin.lang().send(staff, "chat-feedback.ip-target-offline");
                plugin.sanctions().discardDraft(staff);
                return true;
            }
            draft.type(SanctionType.BAN);
            draft.ipAddress(online.getAddress().getAddress().getHostAddress());
        } else {
            draft.type(command.equals("fmute") ? SanctionType.MUTE : SanctionType.BAN);
        }
        SanctionsGUI.openDurationMenu(plugin, staff);
        return true;
    }

    private void handleBan(Player staff, String[] args, Long durationMillis) {
        OfflinePlayer target = resolve(args[0]);
        String reason = reasonFrom(args, 1);
        plugin.sanctions().directBan(staff, target, args[0], durationMillis, reason, true);
    }

    private void handleTimedBan(Player staff, String[] args) {
        if (args.length < 2) {
            plugin.lang().send(staff, "chat-feedback.usage", "command", "/ftempban <jugador> <duración> <motivo>");
            return;
        }
        Long duration = parseDuration(staff, args[1]);
        if (duration == null) {
            return;
        }
        OfflinePlayer target = resolve(args[0]);
        String reason = reasonFrom(args, 2);
        plugin.sanctions().directBan(staff, target, args[0], duration, reason, true);
    }

    private void handleBanIp(Player staff, String[] args, Long durationMillis) {
        Player target = plugin.getServer().getPlayer(args[0]);
        if (target == null) {
            plugin.lang().send(staff, "chat-feedback.ip-target-offline");
            return;
        }
        String reason = reasonFrom(args, 1);
        boolean ok = plugin.sanctions().directBanIp(staff, target, durationMillis, reason, true);
        if (!ok) {
            plugin.lang().send(staff, "chat-feedback.ip-unavailable");
        }
    }

    private void handleTimedBanIp(Player staff, String[] args) {
        if (args.length < 2) {
            plugin.lang().send(staff, "chat-feedback.usage", "command", "/ftempbanip <jugador> <duración> <motivo>");
            return;
        }
        Long duration = parseDuration(staff, args[1]);
        if (duration == null) {
            return;
        }
        Player target = plugin.getServer().getPlayer(args[0]);
        if (target == null) {
            plugin.lang().send(staff, "chat-feedback.ip-target-offline");
            return;
        }
        String reason = reasonFrom(args, 2);
        boolean ok = plugin.sanctions().directBanIp(staff, target, duration, reason, true);
        if (!ok) {
            plugin.lang().send(staff, "chat-feedback.ip-unavailable");
        }
    }

    private void handleMute(Player staff, String[] args, Long durationMillis) {
        OfflinePlayer target = resolve(args[0]);
        String reason = reasonFrom(args, 1);
        plugin.sanctions().directMute(staff, target, args[0], durationMillis, reason, true);
    }

    private void handleTimedMute(Player staff, String[] args) {
        if (args.length < 2) {
            plugin.lang().send(staff, "chat-feedback.usage", "command", "/ftempmute <jugador> <duración> <motivo>");
            return;
        }
        Long duration = parseDuration(staff, args[1]);
        if (duration == null) {
            return;
        }
        OfflinePlayer target = resolve(args[0]);
        String reason = reasonFrom(args, 2);
        plugin.sanctions().directMute(staff, target, args[0], duration, reason, true);
    }

    private void handleKick(Player staff, String[] args) {
        Player target = plugin.getServer().getPlayer(args[0]);
        if (target == null) {
            plugin.lang().send(staff, "chat-feedback.player-offline");
            return;
        }
        String reason = reasonFrom(args, 1);
        plugin.sanctions().directKick(staff, target, reason, true);
    }

    private void handleUnban(Player staff, String[] args) {
        if (args.length < 2) {
            plugin.lang().send(staff, "chat-feedback.usage", "command", "/funban <jugador> <motivo>");
            return;
        }
        String reason = reasonFrom(args, 1);
        plugin.sanctions().unban(staff, args[0], reason);
    }

    private void handleUnmute(Player staff, String[] args) {
        if (args.length < 2) {
            plugin.lang().send(staff, "chat-feedback.usage", "command", "/funmute <jugador> <motivo>");
            return;
        }
        OfflinePlayer target = resolve(args[0]);
        String reason = reasonFrom(args, 1);
        plugin.sanctions().unmute(staff, target, args[0], reason);
    }

    private OfflinePlayer resolve(String name) {
        Player online = plugin.getServer().getPlayerExact(name);
        return online != null ? online : plugin.getServer().getOfflinePlayer(name);
    }

    private String reasonFrom(String[] args, int fromIndex) {
        if (args.length <= fromIndex) {
            return "Sin motivo especificado";
        }
        return String.join(" ", Arrays.copyOfRange(args, fromIndex, args.length));
    }

    private Long parseDuration(Player staff, String label) {
        try {
            return plugin.sanctions().parseDurationMillis(label);
        } catch (Exception e) {
            plugin.lang().send(staff, "chat-feedback.invalid-duration");
            return null;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return plugin.getServer().getOnlinePlayers().stream().map(Player::getName).toList();
        }
        if (args.length == 2 && (alias.equalsIgnoreCase("ftempban") || alias.equalsIgnoreCase("ftempbanip") || alias.equalsIgnoreCase("ftempmute"))) {
            return plugin.sanctions().predefinedDurations();
        }
        return new ArrayList<>();
    }
}
