package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.ReportRepository.*;
import com.freddyold.fstaffcore.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.jetbrains.annotations.NotNull;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Bandeja asíncrona. Un cambio de pantalla invalida cualquier respuesta antigua de SQLite. */
public final class ReportGUI implements Listener {
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd MMM uuuu HH:mm 'UTC'",Locale.ROOT)
            .withZone(ZoneOffset.UTC);
    private final FStaffCore plugin;
    public ReportGUI(FStaffCore plugin) { this.plugin=plugin; }

    static final class Screen implements FStaffGuiHolder {
        final Player viewer;
        final FStaffCore plugin;
        final Inventory inventory;
        final Map<Integer,Ticket> slots=new HashMap<>();
        State state=State.PENDING, decision;
        boolean oldest=true, busy, failed;
        long lastClick;
        int revision,page,pages=1,total;
        String query="";
        Ticket selected;

        Screen(FStaffCore plugin,Player viewer) {
            this.plugin=plugin;
            this.viewer=viewer;
            inventory=Bukkit.createInventory(this,54,plugin.lang().component(viewer,"suite.inbox"));
        }
        @Override public @NotNull Inventory getInventory() { return inventory; }
        String text(String key,String... vars) { return plugin.lang().text(viewer,"suite."+key,vars); }
        String nav(String key) { return plugin.lang().text(viewer,"config-editor."+key); }

        boolean active() {
            return !plugin.isShuttingDown() && StaffAuthorization.canView(viewer,"fstaffmode.use")
                    && viewer.getOpenInventory().getTopInventory().getHolder()==this;
        }

        boolean editable() {
            return selected!=null && selected.state()==State.PENDING &&
                    StaffAuthorization.canExecute(viewer,"fstaffmode.use");
        }

        void reload() {
            if (!active()) return;
            selected=null;
            decision=null;
            slots.clear();
            busy=true;
            failed=false;
            render();
            int generation=++revision;
            plugin.storage().reportPage(state,oldest,query,page,result->{
                if (!active() || revision!=generation) return;
                busy=false;
                failed=result==null;
                if (!failed) {
                    page=result.number();
                    pages=result.pages();
                    total=result.total();
                    for (int i=0;i<result.tickets().size();i++) slots.put(GuiPage.slot(i),result.tickets().get(i));
                }
                render();
            });
        }

        void render() {
            var next=Bukkit.createInventory(this,54);
            next.setItem(45,ItemBuilder.of(Material.ARROW,selected==null || busy ? nav("back") : text(decision==null ? "back-inbox" : "back-case")));
            next.setItem(53,ItemBuilder.of(Material.BARRIER,plugin.lang().text(viewer,"dashboard.close")));
            if (busy || failed) {
                next.setItem(22,ItemBuilder.of(busy?Material.CLOCK:Material.REDSTONE_TORCH,
                        text(busy?"loading":"retry")));
            } else if (selected==null) {
                var stateIcon=switch (state) {
                    case PENDING -> Material.BELL;
                    case RESOLVED -> Material.LIME_DYE;
                    case DISMISSED -> Material.GRAY_DYE;
                };
                next.setItem(46,ItemBuilder.of(Material.CLOCK,plugin.lang().text(viewer,"tracking.button")));
                next.setItem(2,ItemBuilder.of(Material.HOPPER,text(oldest?"oldest":"newest"),text("order-hint")));
                next.setItem(4,ItemBuilder.of(stateIcon,text(state.name().toLowerCase(Locale.ROOT)),
                        text("totals","count",String.valueOf(total)),text("cycle")));
                next.setItem(6,ItemBuilder.of(Material.SPYGLASS,text("search"),
                        query.isEmpty()?text("search-hint"):text("query","value",query)));
                if (!query.isEmpty()) next.setItem(7,ItemBuilder.of(Material.MILK_BUCKET,text("clear")));
                if (slots.isEmpty()) next.setItem(22,ItemBuilder.of(Material.PAPER,text("empty")));
                slots.forEach((slot,row)->next.setItem(slot,ticketItem(row,false)));
                if (page>0) next.setItem(48,ItemBuilder.of(Material.ARROW,nav("previous")));
                if (page+1<pages) next.setItem(50,ItemBuilder.of(Material.ARROW,nav("next")));
                next.setItem(49,ItemBuilder.of(Material.CLOCK,
                        plugin.lang().text(viewer,"config-editor.page","page",String.valueOf(page+1),"pages",String.valueOf(pages)),
                        text("refresh")));
            } else {
                next.setItem(4,ItemBuilder.of(Material.NAME_TAG,text("case","id",String.valueOf(selected.id()),
                        "player",selected.target())));
                next.setItem(22,ticketItem(selected,true));
                if (decision!=null && editable()) {
                    next.setItem(38,ItemBuilder.of(Material.RED_CONCRETE,text("cancel")));
                    next.setItem(40,ItemBuilder.of(Material.LIME_CONCRETE,
                            text(decision==State.RESOLVED?"confirm-resolve":"confirm-dismiss","id",String.valueOf(selected.id())),
                            text("no-sanction")));
                } else {
                    if (viewer.hasPermission("fstaffmode.logs"))
                        next.setItem(20,ItemBuilder.of(Material.BOOK,text("history")));
                    if (viewer.hasPermission("fstaffmode.invsee"))
                        next.setItem(24,ItemBuilder.of(Material.CHEST,text("inspect"),text("requires-online")));
                    if (editable()) {
                        next.setItem(38,ItemBuilder.of(Material.GRAY_DYE,text("dismiss"),text("review")));
                        next.setItem(42,ItemBuilder.of(Material.LIME_DYE,text("resolve"),text("review")));
                    }
                }
            }
            GuiFrame.apply(next);
            HistoryGuiLayout.updateChanged(inventory,next);
        }

        private ItemStack ticketItem(Ticket row,boolean full) {
            var lore=new ArrayList<String>();
            lore.add(text("source","author",row.author()));
            lore.add(text("time","date",DATE.format(Instant.ofEpochMilli(row.created()))));
            if (row.state()==State.PENDING) lore.add(text("age","time",age(row.created(),System.currentTimeMillis())));
            else lore.add(text("reviewer","name",Objects.toString(row.reviewer(),"-")));
            lore.add("");
            if (full) for (String line : HistoryPresentation.wrap(row.reason(),38)) lore.add(ItemBuilder.escape(line));
            else {
                lore.add(ItemBuilder.escape(HistoryPresentation.preview(row.reason(),36)));
                lore.add(text("detail"));
            }
            return ItemBuilder.of(full ? Material.WRITABLE_BOOK : Material.PAPER,
                    text("case","id",String.valueOf(row.id()),"player",row.target()),lore.toArray(String[]::new));
        }
    }

    static String age(long created,long now) {
        long minutes=Math.max(0L,(now-created)/60000L);
        if (minutes>=1440) return minutes/1440+"d "+minutes/60%24+"h";
        if (minutes>=60) return minutes/60+"h "+minutes%60+"m";
        return minutes+"m";
    }

    public static void summary(FStaffCore plugin, Player viewer) {
        if (!StaffAuthorization.canView(viewer,"fstaffmode.use")) return;
        plugin.storage().reportSummary(row -> {
            if (!StaffAuthorization.canView(viewer,"fstaffmode.use")) return;
            if (row == null) { plugin.lang().send(viewer,"tracking.error"); return; }
            plugin.lang().send(viewer,"tracking.stats","pending",String.valueOf(row.pending()),
                    "resolved",String.valueOf(row.resolved()),"dismissed",String.valueOf(row.dismissed()),
                    "age",row.pending()==0 ? "—" : age(row.oldest(),System.currentTimeMillis()));
        });
    }

    public static void open(FStaffCore plugin, Player viewer) {
        if (!StaffAuthorization.canView(viewer,"fstaffmode.use")) return;
        var screen=new Screen(plugin,viewer);
        screen.busy=true;
        screen.render();
        viewer.openInventory(screen.inventory);
        screen.reload();
    }

    @EventHandler public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Screen h)) return;
        event.setCancelled(true);
        if (event.getWhoClicked()!=h.viewer || event.getClick()!=ClickType.LEFT || !h.active()) return;
        int slot=event.getRawSlot();
        if (slot<0 || slot>=54 || event.getCurrentItem()==null || GuiFrame.isDecoration(event.getCurrentItem())) return;
        long now=System.nanoTime();
        if (h.lastClick!=0 && now-h.lastClick<plugin.getConfig().getLong("gui.click-cooldown-ms",250)*1_000_000L) return;
        h.lastClick=now;
        int current=h.revision;
        plugin.getServer().getScheduler().runTask(plugin,()->{
            if (h.active() && current==h.revision) click(h,slot);
        });
    }

    private void click(Screen h,int slot) {
        if (slot==53) { h.viewer.closeInventory(); return; }
        if (slot==45) {
            if (h.decision!=null && !h.busy) { h.decision=null; h.render(); }
            else if (h.selected!=null && !h.busy) h.reload();
            else PanelGUI.openMain(plugin,h.viewer);
            return;
        }
        if (h.busy) return;
        if (h.failed) { if(slot==22) h.reload(); return; }
        if (h.selected!=null) { detail(h,slot); return; }
        if (h.slots.containsKey(slot)) { h.selected=h.slots.get(slot); h.render(); return; }
        switch (slot) {
            case 2 -> { h.oldest=!h.oldest; h.page=0; }
            case 4 -> { h.state=h.state.next(); h.page=0; }
            case 6 -> { search(h); return; }
            case 7 -> { h.query=""; h.page=0; }
            case 46 -> { summary(plugin,h.viewer); return; }
            case 48 -> h.page=Math.max(0,h.page-1);
            case 50 -> h.page=Math.min(h.pages-1,h.page+1);
            case 49 -> { }
            default -> { return; }
        }
        h.reload();
    }

    private void detail(Screen h,int slot) {
        if (h.decision!=null) {
            if (slot==38) { h.decision=null; h.render(); }
            else if (slot==40 && h.editable()) {
                int id=h.selected.id();
                var decision=h.decision;
                h.busy=true;
                int revision=++h.revision;
                h.render();
                plugin.storage().decideReport(id,h.viewer.getName(),decision,changed->{
                    if (!h.active() || h.revision!=revision) return;
                    String key=changed==null ? "error" : !changed ? "stale" : decision==State.RESOLVED ? "done":"removed";
                    plugin.lang().send(h.viewer,"suite."+key,"id",Integer.toString(id));
                    h.reload();
                });
            }
            return;
        }
        if ((slot==38 || slot==42) && h.editable()) {
            h.decision=slot==42?State.RESOLVED:State.DISMISSED;
            h.render();
            return;
        }
        if (slot!=20 && slot!=24) return;
        UUID targetId;
        try { targetId=UUID.fromString(h.selected.targetId()); }
        catch (IllegalArgumentException e) { plugin.lang().send(h.viewer,"suite.unavailable"); return; }
        if (slot==20 && h.viewer.hasPermission("fstaffmode.logs")) {
            UnifiedHistoryGUI.open(plugin,h.viewer,Bukkit.getOfflinePlayer(targetId),()->resume(h));
        } else if (slot==24 && h.viewer.hasPermission("fstaffmode.invsee")) {
            var target=Bukkit.getPlayer(targetId);
            if (target==null || !h.viewer.canSee(target)) plugin.lang().send(h.viewer,"suite.unavailable");
            else InvseeGUI.open(h.viewer,target,()->resume(h));
        }
    }

    private void resume(Screen h) {
        if (!StaffAuthorization.canView(h.viewer,"fstaffmode.use")) return;
        h.viewer.openInventory(h.inventory);
        h.reload();
    }

    private void search(Screen h) {
        h.viewer.closeInventory();
        plugin.lang().send(h.viewer,"suite.prompt");
        plugin.chatInput().request(h.viewer,value->{
            if (!GuiChatReturn.isPersonalInventory(h.viewer.getOpenInventory().getType())) return;
            String term=value.strip();
            if (!term.equalsIgnoreCase("cancel") && !term.equalsIgnoreCase("cancelar")) {
                if (term.length()>32) plugin.lang().send(h.viewer,"suite.too-long");
                else { h.query=term; h.page=0; }
            }
            resume(h);
        });
    }
}
