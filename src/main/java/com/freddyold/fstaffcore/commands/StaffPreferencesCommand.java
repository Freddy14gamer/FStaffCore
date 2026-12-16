package com.freddyold.fstaffcore.commands;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.staff.StaffPreferences;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** Routes only the acting player's preferences; never writes global settings. */
final class StaffPreferencesCommand {
    static final List<String> COMMANDS = List.of("preferencias", "prefs", "pref", "preferences");
    private static final List<String> LANGUAGE = List.of("idioma", "lang", "language");
    private static final List<String> DISCONNECT = List.of("desconexion", "desconexión", "disconnect");
    private final FStaffCore plugin;

    StaffPreferencesCommand(FStaffCore plugin) { this.plugin = plugin; }

    void run(Player player, String[] args) {
        if (!canView(player)) return;
        if (args.length == 1) {
            StaffPreferences.Disconnect mode = plugin.staffPreferences().disconnect(player);
            send(player, "title");
            send(player, "current-language", "language", plugin.lang().getPlayerLanguage(player));
            send(player, "current-disconnect", "mode", label(player, mode));
            if (!featureEnabled()) send(player, "policy-disabled");
            else if (mode == StaffPreferences.Disconnect.AUTO && !canSelectAuto(player)) send(player, "auto-denied");
            send(player, "usage");
            return;
        }
        if (args.length != 3) { send(player, "usage"); return; }
        String field = normalize(args[1]);
        if (LANGUAGE.contains(field)) setLanguage(player, args[2]);
        else if (DISCONNECT.contains(field)) setDisconnect(player, args[2]);
        else send(player, "usage");
    }

    void legacyLanguage(Player player, String[] args) {
        if (!canView(player)) return;
        if (args.length == 1) sendLanguages(player);
        else if (args.length == 2) setLanguage(player, args[1]);
        else send(player, "language-usage");
    }

    void help(Player player) {
        if (StaffAuthorization.canView(player, "fstaffmode.use")) send(player, "help");
    }

    List<String> complete(Player player, String[] args) {
        if (!StaffAuthorization.canView(player, "fstaffmode.use")) return List.of();
        if (args.length == 2 && LANGUAGE.contains(normalize(args[0]))) return matches(availableLanguages(), args[1]);
        if (!COMMANDS.contains(normalize(args[0]))) return List.of();
        boolean spanish = "es".equalsIgnoreCase(plugin.lang().getPlayerLanguage(player));
        boolean canSetDisconnect = StaffAuthorization.canExecute(player, "fstaffmode.freeze");
        if (args.length == 2) {
            List<String> fields = canSetDisconnect
                    ? (spanish ? List.of("idioma", "desconexion", "lang", "disconnect")
                               : List.of("lang", "disconnect", "idioma", "desconexion"))
                    : (spanish ? List.of("idioma", "lang") : List.of("lang", "idioma"));
            return matches(fields, args[1]);
        }
        if (args.length != 3) return List.of();
        String field = normalize(args[1]);
        if (LANGUAGE.contains(field)) return matches(availableLanguages(), args[2]);
        if (!DISCONNECT.contains(field) || !canSetDisconnect) return List.of();
        var modes = new java.util.ArrayList<>(spanish ? List.of("heredar", "revision", "manual", "inherit", "review")
                : List.of("inherit", "review", "manual", "heredar", "revision"));
        if (canSelectAuto(player)) modes.add("auto");
        return matches(modes, args[2]);
    }

    private void setLanguage(Player player, String value) {
        String code = availableLanguages().stream().filter(candidate -> candidate.equalsIgnoreCase(value)).findFirst().orElse(null);
        if (code == null) { send(player, "language-invalid"); sendLanguages(player); return; }
        if (!plugin.staffPreferences().setLanguage(player, code)) { send(player, "save-error"); return; }
        plugin.lang().send(player, "general.language-changed");
    }

    private void setDisconnect(Player player, String value) {
        if (!StaffAuthorization.canExecute(player, "fstaffmode.freeze")) {
            plugin.lang().send(player, "general.no-permission");
            return;
        }
        StaffPreferences.Disconnect mode = disconnectMode(value);
        if (mode == null) { send(player, "disconnect-usage"); return; }
        var prefs = plugin.staffPreferences();
        if (mode == StaffPreferences.Disconnect.AUTO) {
            if (!featureEnabled()) { send(player, "policy-disabled"); return; }
            if (!canSelectAuto(player)) { send(player, "auto-denied"); return; }
        }
        if (!prefs.setDisconnect(player, mode)) { send(player, "save-error"); return; }
        send(player, "disconnect-saved", "mode", label(player, mode));
        if (!featureEnabled()) send(player, "policy-disabled");
    }

    static StaffPreferences.Disconnect disconnectMode(String value) {
        return switch (normalize(value)) {
            case "inherit", "heredar" -> StaffPreferences.Disconnect.INHERIT;
            case "review", "revision", "revisión" -> StaffPreferences.Disconnect.REVIEW;
            case "manual" -> StaffPreferences.Disconnect.MANUAL;
            case "auto", "automatic", "automático", "automatico" -> StaffPreferences.Disconnect.AUTO;
            default -> null;
        };
    }

    private static String normalize(String value) { return value.toLowerCase(Locale.ROOT); }

    private boolean canView(Player player) {
        if (StaffAuthorization.canView(player, "fstaffmode.use")) return true;
        plugin.lang().send(player, "general.no-permission");
        return false;
    }

    private boolean featureEnabled() { return plugin.getConfig().getBoolean("freeze.disconnect-ban.enabled", false); }
    private boolean canSelectAuto(Player player) {
        return plugin.staffPreferences().canAuto(player);
    }
    private List<String> availableLanguages() { return plugin.lang().availableLanguages().stream().sorted().toList(); }
    private void sendLanguages(Player player) {
        plugin.lang().send(player, "chat-feedback.languages", "list", String.join(", ", availableLanguages()));
    }
    private String label(Player player, StaffPreferences.Disconnect mode) {
        return plugin.lang().text(player, "staff-prefs.mode-" + normalize(mode.name()));
    }
    private void send(Player player, String key, String... placeholders) {
        plugin.lang().send(player, "staff-prefs." + key, placeholders);
    }
    private static List<String> matches(List<String> options, String input) {
        return options.stream().filter(option -> normalize(option).startsWith(normalize(input))).toList();
    }
}
