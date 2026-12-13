package com.freddyold.fstaffcore.ranks;

import com.freddyold.fstaffcore.FStaffCore;

import java.util.List;

/**
 * The exact list of fstaffmode.* permissions this plugin declares, read
 * straight from plugin.yml (via Bukkit's own parsed PluginDescriptionFile)
 * instead of a hand-maintained duplicate list - so it can never drift out
 * of sync with the permissions actually declared there. Used both by the
 * rank GUI's permission picker (a filtered, scoped list instead of every
 * permission on the server, which is what made it confusing before) and
 * by RankManager when seeding the default rank ladder.
 */
public final class FStaffPermissions {

    private FStaffPermissions() {
    }

    public static List<String> all(FStaffCore plugin) {
        return plugin.getDescription().getPermissions().stream()
                .map(org.bukkit.permissions.Permission::getName)
                .filter(name -> name.startsWith("fstaffmode."))
                .sorted()
                .toList();
    }
}
