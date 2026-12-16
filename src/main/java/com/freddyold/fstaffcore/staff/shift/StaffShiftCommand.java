package com.freddyold.fstaffcore.staff.shift;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.staff.StaffSession;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

public final class StaffShiftCommand implements TabExecutor, Listener {
    private static final String PERMISSION = "fstaffmode.use";
    private final FStaffCore plugin;
    private final ShiftLedger ledger = new ShiftLedger(System::nanoTime);
    private BukkitTask heartbeat;

    public StaffShiftCommand(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Use /fshift as a staff player in game.");
            return true;
        }
        UUID id = player.getUniqueId();
        if (!allowed(player)) {
            forget(id);
            plugin.lang().send(player, "general.no-permission");
            return true;
        }
        StaffSession session = plugin.staffMode().getSession(player);
        String action = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        if (action.equals("status") && args.length <= 1) {
            if (session == null) {
                forget(id);
                send(player, "inactive");
            } else {
                var current = ledger.get(id, session);
                send(player, "active", "elapsed", elapsed(session));
                reportReminder(player, current);
            }
        } else if (action.equals("help") && args.length == 1) {
            send(player, "usage");
        } else if (!List.of("break", "snooze", "check", "end").contains(action)) {
            send(player, "usage");
        } else if (session == null) {
            forget(id);
            send(player, "inactive");
        } else {
            switch (action) {
                case "break" -> setBreak(player, session, args);
                case "snooze" -> snooze(player, session, args);
                case "check" -> check(player, session, args);
                case "end" -> {
                    if (args.length != 1) send(player, "usage");
                    else {
                        var current = ledger.get(id, session);
                        send(player, "preview", "elapsed", elapsed(session));
                        checklist(player, current);
                        send(player, "preview-only");
                    }
                }
                default -> throw new AssertionError(action);
            }
        }
        return true;
    }

    private boolean allowed(Player player) {
        return !plugin.isShuttingDown() && StaffAuthorization.canView(player, PERMISSION);
    }

    private String elapsed(StaffSession session) {
        return ShiftLedger.elapsed(session.enteredAtMillis(), System.currentTimeMillis());
    }

    private void send(Player player, String key, String... args) {
        plugin.lang().send(player, "shift." + key, args);
    }

    private void reportReminder(Player player, ShiftLedger.Entry entry) {
        if (entry == null || !entry.hasReminder()) send(player, "break-off");
        else {
            long remaining = entry.remainingMinutes();
            if (remaining > 0) send(player, "break-in", "minutes", Long.toString(remaining));
            else send(player, "break-due-state");
        }
    }

    private void setBreak(Player player, StaffSession session, String[] args) {
        UUID id = player.getUniqueId();
        if (args.length == 1) {
            reportReminder(player, ledger.get(id, session));
            return;
        }
        if (args.length == 2 && args[1].equalsIgnoreCase("off")) {
            var current = ledger.get(id, session);
            if (current != null) {
                current.disableReminder();
                if (current.completedCount() == 0) forget(id);
            }
            send(player, "break-off");
            return;
        }
        if (args.length == 2 && args[1].matches("[0-9]{1,3}")) {
            int minutes = Integer.parseInt(args[1]);
            if (ShiftLedger.isValidMinutes(minutes)) {
                ledger.getOrCreate(id, session).schedule(minutes);
                ensureHeartbeat();
                send(player, "break-in", "minutes", Integer.toString(minutes));
                return;
            }
        }
        send(player, "break-usage");
    }

    private void snooze(Player player, StaffSession session, String[] args) {
        if (args.length != 1) {
            send(player, "usage");
            return;
        }
        var current = ledger.get(player.getUniqueId(), session);
        if (current == null || !current.snooze()) send(player, "snooze-unavailable");
        else send(player, "snoozed");
    }

    private void check(Player player, StaffSession session, String[] args) {
        UUID id = player.getUniqueId();
        if (args.length == 1) {
            checklist(player, ledger.get(id, session));
            return;
        }
        if (args.length != 3 || (!args[1].equalsIgnoreCase("mark") && !args[1].equalsIgnoreCase("unmark"))) {
            send(player, "check-usage");
            return;
        }
        var item = ShiftChecklist.parse(args[2]);
        if (item.isEmpty()) {
            send(player, "check-usage");
            return;
        }
        boolean mark = args[1].equalsIgnoreCase("mark");
        var current = mark ? ledger.getOrCreate(id, session) : ledger.get(id, session);
        if (current != null) {
            current.setCompleted(item.get(), mark);
            if (!mark && current.completedCount() == 0 && !current.hasReminder()) forget(id);
            else ensureHeartbeat();
        }
        send(player, mark ? "marked" : "unmarked",
                "task", plugin.lang().text(player, "shift.task." + item.get().key()));
    }

    private void checklist(Player player, ShiftLedger.Entry entry) {
        send(player, "check-title", "done", Integer.toString(entry == null ? 0 : entry.completedCount()),
                "total", Integer.toString(ShiftChecklist.values().length));
        for (ShiftChecklist item : ShiftChecklist.values()) {
            send(player, entry != null && entry.isCompleted(item) ? "check-done" : "check-open",
                    "task", plugin.lang().text(player, "shift.task." + item.key()));
        }
    }

    private void ensureHeartbeat() {
        if (heartbeat != null) return;
        heartbeat = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            ledger.pulse((id, remembered) -> {
                Player player = plugin.getServer().getPlayer(id);
                return allowed(player) && plugin.staffMode().getSession(player) == remembered;
            }, id -> {
                Player player = plugin.getServer().getPlayer(id);
                if (allowed(player)) send(player, "break-due");
            });
            stopIfEmpty();
        }, 20L, 20L);
    }

    public void stop() {
        if (heartbeat != null) {
            heartbeat.cancel();
            heartbeat = null;
        }
        ledger.clear();
    }

    private void stopIfEmpty() {
        if (ledger.isEmpty()) stop();
    }

    private void forget(UUID player) {
        ledger.forget(player);
        stopIfEmpty();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        forget(event.getPlayer().getUniqueId());
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!(sender instanceof Player player) || !allowed(player) || args.length == 0) return List.of();
        if (args.length == 1) return starts(List.of("status", "break", "snooze", "check", "end", "help"), args[0]);
        if (!plugin.staffMode().isInStaffMode(player)) return List.of();
        if (args[0].equalsIgnoreCase("break") && args.length == 2) {
            return starts(List.of("off", "5", "15", "30", "60", "120"), args[1]);
        }
        if (args[0].equalsIgnoreCase("check")) {
            if (args.length == 2) return starts(List.of("mark", "unmark"), args[1]);
            if (args.length == 3 && (args[1].equalsIgnoreCase("mark") || args[1].equalsIgnoreCase("unmark"))) {
                return starts(ShiftChecklist.keys(), args[2]);
            }
        }
        return List.of();
    }

    private static List<String> starts(List<String> values, String prefix) {
        String query = prefix.toLowerCase(Locale.ROOT);
        return values.stream().filter(value -> value.startsWith(query)).toList();
    }
}
