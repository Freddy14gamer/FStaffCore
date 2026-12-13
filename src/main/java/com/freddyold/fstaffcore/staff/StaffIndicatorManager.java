package com.freddyold.fstaffcore.staff;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

/**
 * Colors a staff member's name tag above their head - but WHO sees it
 * depends on the viewer: other staff always see it, regular players only
 * once the staff member's vanish is off. Bukkit has no per-viewer "only
 * some people see this nametag color" API on its own; a scoreboard Team's
 * prefix/color applies to everyone sharing that scoreboard. The real
 * mechanism here is giving every online player their OWN personal
 * scoreboard (a clone of the server's main one) and only adding the
 * indicator team entry to the scoreboards of viewers who should see it -
 * that's what makes the same staff member look different to different
 * people at the same time.
 */
public class StaffIndicatorManager {

    private static final String TEAM_NAME = "fstaff_indicator";

    private final FStaffCore plugin;

    public StaffIndicatorManager(FStaffCore plugin) {
        this.plugin = plugin;
    }

    /** Gives a newly joined player their own scoreboard so their view can differ from everyone else's. */
    public void initializePlayer(Player player) {
        if (player.getScoreboard() == Bukkit.getScoreboardManager().getMainScoreboard()) {
            player.setScoreboard(Bukkit.getScoreboardManager().getNewScoreboard());
        }
        ensureTeam(player.getScoreboard());
        refreshForViewer(player);
    }

    /** Recomputes, for one viewer, which currently-online staff members should show the indicator on their own scoreboard. */
    public void refreshForViewer(Player viewer) {
        Scoreboard board = viewer.getScoreboard();
        Team team = ensureTeam(board);

        for (Player staffMember : plugin.getServer().getOnlinePlayers()) {
            if (!plugin.staffMode().isInStaffMode(staffMember)) {
                team.removeEntry(staffMember.getName());
                continue;
            }
            boolean viewerIsStaff = viewer.hasPermission("fstaffmode.use");
            boolean staffIsVanished = plugin.vanish().isVanished(staffMember);
            boolean shouldSee = viewerIsStaff || (!staffIsVanished
                    && plugin.getConfig().getBoolean("general.staff-indicator-public", false));

            if (shouldSee && !team.hasEntry(staffMember.getName())) {
                team.addEntry(staffMember.getName());
            } else if (!shouldSee && team.hasEntry(staffMember.getName())) {
                team.removeEntry(staffMember.getName());
            }
        }
    }

    /** Call after anything that changes who should see the indicator: staff mode toggle, vanish toggle. */
    public void refreshEveryone() {
        for (Player viewer : plugin.getServer().getOnlinePlayers()) {
            refreshForViewer(viewer);
        }
    }

    private Team ensureTeam(Scoreboard board) {
        Team team = board.getTeam(TEAM_NAME);
        if (team == null) {
            team = board.registerNewTeam(TEAM_NAME);
        }
        String prefix = plugin.getConfig().getString("general.staff-indicator-prefix", "");
        team.setPrefix(org.bukkit.ChatColor.translateAlternateColorCodes('&', prefix));
        return team;
    }

    public void clearOnQuit(Player player) {
        Scoreboard board = player.getScoreboard();
        Team team = board.getTeam(TEAM_NAME);
        if (team != null && team.hasEntry(player.getName())) {
            team.removeEntry(player.getName());
        }
    }
}
