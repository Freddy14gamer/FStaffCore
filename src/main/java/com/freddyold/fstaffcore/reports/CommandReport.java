package com.freddyold.fstaffcore.reports;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.gui.GenericPlayerSelector;
import com.freddyold.fstaffcore.gui.SubmitReportGUI;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** /report es público. Las rutas visual y directa comparten identidad, visibilidad y espera. */
public class CommandReport implements CommandExecutor, TabCompleter {
    private final FStaffCore plugin;

    public CommandReport(FStaffCore plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player reporter)) {
            sender.sendMessage("Este comando solo puede usarse en el juego.");
            return true;
        }
        if (!plugin.reports().ready(reporter)) return true;
        if (args.length == 0) {
            SubmitReportGUI.select(plugin, reporter);
            return true;
        }
        Player target = plugin.getServer().getPlayerExact(args[0]);
        if (args.length == 1) SubmitReportGUI.open(plugin, reporter, target);
        else plugin.reports().submit(reporter, target, String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player reporter) || args.length != 1) return List.of();
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return plugin.getServer().getOnlinePlayers().stream()
                .filter(target -> GenericPlayerSelector.publicCandidate(reporter, target))
                .map(Player::getName).filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }
}
