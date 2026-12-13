package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.GuiFrame;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.scheduler.BukkitTask;
import java.util.*;

/** Una tarea síncrona para todas las sesiones activas. Se detiene al cerrar la última. */
public final class MenuEffects implements Listener {
    private final FStaffCore plugin;
    private final Map<UUID,Session> sessions = new HashMap<>();
    private final Set<UUID> reduced = new HashSet<>(), quiet = new HashSet<>();
    private final Map<UUID,Long> lastClick = new HashMap<>();
    private BukkitTask clock;
    private Material pulse, trail;
    private int period;

    public MenuEffects(FStaffCore plugin) { this.plugin=plugin; reload(); }

    private static final class Session {
        final Player viewer;
        final Inventory inventory;
        final int[] path;
        int frame;

        Session(Player player,Inventory inventory) {
            viewer=player;
            this.inventory=inventory;
            path=inventory.getHolder() instanceof InvseeGUIHolder
                    ? new int[]{46,47,48,50,51,52} : GuiFrame.perimeter(inventory.getSize());
        }

        void tick(Material head,Material trail) {
            for (int i=frame;i<path.length+frame;i+=path.length/2) {
                GuiFrame.paint(inventory,path[Math.floorMod(i-2,path.length)],null);
                GuiFrame.paint(inventory,path[Math.floorMod(i-1,path.length)],trail);
                GuiFrame.paint(inventory,path[i%path.length],head);
            }
            frame=(frame+1)%path.length;
        }

        void reset() {
            for (int slot : path) GuiFrame.paint(inventory,slot,null);
        }
    }

    public boolean motionAllowed() { return plugin.getConfig().getBoolean("gui.theme.animate-borders",true); }
    public boolean soundsAllowed() { return plugin.getConfig().getBoolean("gui.theme.click-sounds",true); }
    boolean moving(Player p) { return motionAllowed() && !reduced.contains(p.getUniqueId()); }
    boolean audible(Player p) { return soundsAllowed() && !quiet.contains(p.getUniqueId()); }

    void toggle(Player p,boolean animation) {
        var ids=animation ? reduced : quiet;
        if (!ids.add(p.getUniqueId())) ids.remove(p.getUniqueId());
        if (animation) {
            remove(p,true);
            track(p,p.getOpenInventory().getTopInventory());
        }
    }

    public void reload() {
        stop();
        pulse=GuiFrame.theme("pulse-material",Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        trail=GuiFrame.theme("accent-material",Material.CYAN_STAINED_GLASS_PANE);
        period=Math.max(5,Math.min(40,plugin.getConfig().getInt("gui.theme.motion-interval-ticks",6)));
        for (var viewer : plugin.getServer().getOnlinePlayers()) track(viewer,viewer.getOpenInventory().getTopInventory());
    }

    private void track(Player player,Inventory inv) {
        if (inv==null || !moving(player) || plugin.isShuttingDown() || !(inv.getHolder() instanceof FStaffGuiHolder)
                || inv.getHolder() instanceof ReadOnlyContainerGUIHolder || inv.getSize()<18) return;
        sessions.put(player.getUniqueId(),new Session(player,inv));
        if (clock==null) clock=plugin.getServer().getScheduler().runTaskTimer(plugin,this::tick,1L,period);
    }

    private void tick() {
        var iterator=sessions.values().iterator();
        while (iterator.hasNext()) {
            Session s=iterator.next();
            if (!s.viewer.isOnline() || s.viewer.getOpenInventory().getTopInventory().getHolder()!=s.inventory.getHolder()) {
                iterator.remove();
                continue;
            }
            s.tick(pulse,trail);
        }
        pauseIfEmpty();
    }

    private void pauseIfEmpty() {
        if (sessions.isEmpty() && clock!=null) { clock.cancel(); clock=null; }
    }

    private void remove(Player player,boolean reset) {
        var old=sessions.remove(player.getUniqueId());
        if (reset && old!=null) old.reset();
        pauseIfEmpty();
    }

    public void stop() {
        sessions.values().forEach(Session::reset);
        sessions.clear();
        pauseIfEmpty();
    }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void onOpen(InventoryOpenEvent e) {
        if (e.getPlayer() instanceof Player p) track(p,e.getInventory());
    }

    @EventHandler public void onClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player p) {
            var session=sessions.get(p.getUniqueId());
            if (session!=null && session.inventory.getHolder()==e.getInventory().getHolder()) remove(p,true);
        }
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) {
        remove(e.getPlayer(),false);
        UUID id=e.getPlayer().getUniqueId();
        quiet.remove(id); reduced.remove(id); lastClick.remove(id);
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof FStaffGuiHolder holder)) return;
        e.setCancelled(true);
        if (holder instanceof ReadOnlyContainerGUIHolder || !(e.getWhoClicked() instanceof Player p)
                || e.getClick()!=ClickType.LEFT || e.getRawSlot()<0 || e.getRawSlot()>=e.getInventory().getSize()
                || (holder instanceof InvseeGUIHolder && e.getRawSlot()<42) || !audible(p)
                || e.getCurrentItem()==null || e.getCurrentItem().getType().isAir() || GuiFrame.isDecoration(e.getCurrentItem())) return;
        long now=System.nanoTime();
        var last=lastClick.get(p.getUniqueId());
        if (last!=null && now-last<160_000_000L) return;
        lastClick.put(p.getUniqueId(),now);
        p.playSound(p.getLocation(),Sound.UI_BUTTON_CLICK,0.23f,1.25f);
    }
}
