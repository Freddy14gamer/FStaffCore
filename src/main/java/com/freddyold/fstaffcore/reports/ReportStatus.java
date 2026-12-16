package com.freddyold.fstaffcore.reports;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.OwnReportRepository;
import com.freddyold.fstaffcore.storage.ReportRepository.Receipt;
import com.freddyold.fstaffcore.storage.ReportRepository.State;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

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
            var message = plugin.lang().chatComponent(player,"tracking.reminder",
                    "count",Integer.toString(summary.pending()));
            player.sendMessage(message.clickEvent(ClickEvent.runCommand("/fs reports")));
        });
    }

    public static void notifyOwner(FStaffCore plugin, String owner, int id, boolean resolved) {
        if (owner == null || plugin.isShuttingDown()) return;
        java.util.UUID uuid;
        try { uuid = java.util.UUID.fromString(owner); }
        catch (IllegalArgumentException ignored) { return; }
        Player player = plugin.getServer().getPlayer(uuid);
        if (StaffAuthorization.sameSession(player)) {
            var message = plugin.lang().chatComponent(player,resolved ? "tracking.closed" : "tracking.rejected",
                    "id",Integer.toString(id));
            player.sendMessage(message.clickEvent(openReceipt(id)));
        }
    }

    private static ClickEvent openReceipt(int id) {
        return ClickEvent.runCommand("/myreports " + id);
    }

    public ReportStatus(FStaffCore plugin) { this.plugin = plugin; }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return false;
        if (args.length == 0) {
            showPage(player, null, 1, true);
            return true;
        }

        try {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "page", "pagina", "página" -> {
                    if (args.length != 2) return usage(player);
                    showPage(player, null, pageNumber(args[1]), false);
                }
                case "status", "estado" -> {
                    if (args.length < 2 || args.length > 3) return usage(player);
                    State state = parseState(args[1]);
                    if (state == null) return usage(player);
                    showPage(player, state, args.length == 3 ? pageNumber(args[2]) : 1, false);
                }
                case "summary", "resumen" -> {
                    if (args.length != 1) return usage(player);
                    showSummary(player);
                }
                default -> {
                    if (args.length != 1) return usage(player);
                    String raw = args[0].startsWith("#") ? args[0].substring(1) : args[0];
                    int id = Integer.parseInt(raw);
                    if (id <= 0) return usage(player);
                    showDetail(player, id);
                }
            }
        } catch (NumberFormatException ex) {
            return usage(player);
        }
        return true;
    }

    private boolean usage(Player player) {
        plugin.lang().send(player, "tracking.usage");
        plugin.lang().send(player, "tracking.usage-navigation");
        return true;
    }

    private static int pageNumber(String raw) {
        int page = Integer.parseInt(raw);
        if (page < 1 || page > OwnReportRepository.MAX_PAGE) throw new NumberFormatException();
        return page;
    }

    private static State parseState(String raw) {
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "pending", "pendiente", "pendientes" -> State.PENDING;
            case "resolved", "resuelto", "resueltos" -> State.RESOLVED;
            case "dismissed", "descartado", "descartados" -> State.DISMISSED;
            default -> null;
        };
    }

    private static String stateKey(State state) {
        return state.name().toLowerCase(Locale.ROOT);
    }

    private Component receiptLine(Player player, Receipt row) {
        return plugin.lang().chatComponent(player,"tracking." + stateKey(row.state()),
                "id",Integer.toString(row.id()),"player",row.target());
    }

    private void showPage(Player player, State state, int number, boolean defaultPage) {
        plugin.storage().personalReportPage(player.getUniqueId(), state, number, page -> {
            if (!StaffAuthorization.sameSession(player)) return;
            var lang = plugin.lang();
            if (page == null) { lang.send(player,"tracking.error"); return; }
            if (page.rows().isEmpty() && number == 1) { lang.send(player,"tracking.none"); return; }
            if (defaultPage) {
                lang.send(player,"tracking.mine");
            } else {
                var filter = state == null ? lang.text(player, "tracking.filter-all")
                                           : lang.text(player, "tracking.state-" + stateKey(state));
                lang.send(player, "tracking.page-heading", "filter", filter, "page", Integer.toString(number));
            }
            if (page.rows().isEmpty()) lang.send(player,"tracking.none");
            for (var row : page.rows()) {
                player.sendMessage(receiptLine(player, row).clickEvent(openReceipt(row.id())));
            }
            if (number > 1) sendPageLink(player, "previous", state, number - 1);
            if (page.hasNext()) sendPageLink(player, "next", state, number + 1);
        });
    }

    private void sendPageLink(Player player, String direction, State state, int number) {
        var message = plugin.lang().chatComponent(player, "tracking.page-" + direction,
                "page", Integer.toString(number));
        var command = state == null ? "/myreports page " : "/myreports status " + stateKey(state) + " ";
        player.sendMessage(message.clickEvent(ClickEvent.runCommand(command + number)));
    }

    private void showSummary(Player player) {
        plugin.storage().personalReportSummary(player.getUniqueId(), counts -> {
            if (!StaffAuthorization.sameSession(player)) return;
            if (counts == null) {
                plugin.lang().send(player,"tracking.error");
                return;
            }
            plugin.lang().send(player, "tracking.personal-summary",
                    "pending", Long.toString(counts.pending()),
                    "resolved", Long.toString(counts.resolved()),
                    "dismissed", Long.toString(counts.dismissed()));
        });
    }

    private void showDetail(Player player, int id) {
        plugin.storage().personalReportDetail(player.getUniqueId(), id, result -> {
            if (!StaffAuthorization.sameSession(player)) return;
            var lang = plugin.lang();
            if (result == null) { lang.send(player,"tracking.error"); return; }
            if (result.isEmpty()) { lang.send(player,"tracking.none"); return; }
            var detail = result.get();
            var row = detail.receipt();
            lang.send(player, "tracking.detail-heading", "id", Integer.toString(row.id()));
            player.sendMessage(receiptLine(player, row));
            if (detail.createdAt() > 0) {
                var locale = Locale.forLanguageTag(lang.getPlayerLanguage(player));
                String date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                        .withLocale(locale).withZone(ZoneOffset.UTC).format(Instant.ofEpochMilli(detail.createdAt()));
                lang.send(player, "tracking.detail-received", "date", date, "age", age(detail.createdAt()));
            } else {
                lang.send(player, "tracking.detail-date-unknown");
            }
            lang.send(player, "tracking.detail-" + stateKey(row.state()));
        });
    }

    private static String age(long createdAt) {
        long minutes = TimeUnit.MILLISECONDS.toMinutes(Math.max(0, System.currentTimeMillis() - createdAt));
        if (minutes >= 1_440) return (minutes / 1_440) + "d";
        if (minutes >= 60) return (minutes / 60) + "h";
        return minutes + "m";
    }
}
