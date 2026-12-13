package com.freddyold.fstaffcore.analyzer;

import com.freddyold.fstaffcore.FStaffCore;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAnimationEvent;

/**
 * Feeds AnalyzerManager.recordClick() on every left-click swing. Without
 * this, the analyzer's CPS check always read 0 - AnalyzerManager exposed
 * recordClick() from the start, but nothing ever actually called it.
 * Recording is cheap (a deque append + trim) so this runs for every
 * player unconditionally, not just ones under active investigation - the
 * expensive part the design avoids is the ANALYSIS, not the buffering.
 */
public class AnalyzerClickListener implements Listener {

    private final FStaffCore plugin;

    public AnalyzerClickListener(FStaffCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onSwing(PlayerAnimationEvent event) {
        plugin.analyzer().recordClick(event.getPlayer());
        plugin.analyzer().recordSwingForReaction(event.getPlayer());
    }
}
