package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.ReportRepository;
import com.freddyold.fstaffcore.storage.ReportRepository.*;
import com.freddyold.fstaffcore.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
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
    private static final int BACK_SLOT=45, REFRESH_SLOT=49, CLOSE_SLOT=53, FIRST_LOAD_RETRY_SLOT=22;
    private static final int SAVED_VIEW_SLOT=1, RECENCY_SLOT=5, RESET_SLOT=8, JUMP_SLOT=51, MARK_CASE_SLOT=46;
    // One session-only store per plugin instance. It never keeps plugin or Player references.
    private static final Map<FStaffCore,ReportInboxPreferences> PREFERENCES=new WeakHashMap<>();

    private static ReportInboxPreferences preferences(FStaffCore plugin) {
        return PREFERENCES.computeIfAbsent(plugin,ignored -> new ReportInboxPreferences());
    }
    private final FStaffCore plugin;
    public ReportGUI(FStaffCore plugin) { this.plugin=plugin; }

    static final class Screen implements FStaffGuiHolder {
        final Player viewer;
        final FStaffCore plugin;
        final Inventory inventory;
        final UUID target;
        final Runnable returnToHistory;
        final Map<Integer,Ticket> slots=new HashMap<>();
        State state=State.PENDING, decision;
        boolean oldest=true, busy, failed;
        private ViewKey snapshot;
        ReportInboxPreferences.Recency recency=ReportInboxPreferences.Recency.ANY;
        boolean savedOnly;
        long lastClick;
        int revision,page,pages=1,total;
        String query="";
        Ticket selected;

        Screen(FStaffCore plugin,Player viewer) { this(plugin, viewer, null, "", null); }

        Screen(FStaffCore plugin, Player viewer, UUID target, String targetName, Runnable returnToHistory) {
            this.plugin=plugin;
            this.viewer=viewer;
            this.target=target;
            this.returnToHistory=returnToHistory;
            inventory=Bukkit.createInventory(this,54,target==null ? plugin.lang().component(viewer,"suite.inbox")
                    : plugin.lang().component(viewer, "suite.inbox-target", "player", targetName));
        }
        @Override public @NotNull Inventory getInventory() { return inventory; }
        String text(String key,String... vars) { return plugin.lang().text(viewer,"suite."+key,vars); }
        String nav(String key) { return plugin.lang().text(viewer,"config-editor."+key); }
        String feature(String key,String... vars) { return plugin.lang().text(viewer,"fs-inbox-features."+key,vars); }

        boolean active() {
            return !plugin.isShuttingDown() && StaffAuthorization.canView(viewer,"fstaffmode.use")
                    && (target==null || StaffAuthorization.canView(viewer,"fstaffmode.logs"))
                    && viewer.getOpenInventory().getTopInventory().getHolder()==this;
        }

        boolean editable() {
            return selected!=null && selected.state()==State.PENDING &&
                    StaffAuthorization.canExecute(viewer,"fstaffmode.use");
        }

        private record ViewKey(State state, boolean oldest, String query, int page,
                               ReportInboxPreferences.Recency recency, Set<Integer> bookmarks) { }

        private ViewKey viewKey() {
            return new ViewKey(state,oldest,query,page,recency,
                    savedOnly ? preferences(plugin).bookmarks(viewer.getUniqueId()) : null);
        }

        private boolean hasChangedFilters() {
            return state!=State.PENDING || !oldest || !query.isEmpty() || page!=0
                    || savedOnly || recency!=ReportInboxPreferences.Recency.ANY;
        }

        void resetFilters() {
            if (!hasChangedFilters()) return;
            state=State.PENDING;
            oldest=true;
            query="";
            recency=ReportInboxPreferences.Recency.ANY;
            savedOnly=false;
            page=0;
            reload();
        }

        private boolean hasPageSnapshot() { return viewKey().equals(snapshot); }

        boolean canInteract(int slot) {
            if (slot==BACK_SLOT || slot==CLOSE_SLOT) return true;
            if (busy) return false;
            return !failed || slot==(hasPageSnapshot() ? REFRESH_SLOT : FIRST_LOAD_RETRY_SLOT);
        }

        void reload() { load(false); }

        void refresh() { load(true); }

        private void load(boolean retainSnapshot) {
            if (!active() || (retainSnapshot && busy)) return;
            ViewKey view=viewKey();
            if (!retainSnapshot || selected!=null || !view.equals(snapshot)) {
                snapshot=null;
                slots.clear();
            }
            selected=null;
            decision=null;
            busy=true;
            failed=false;
            int generation=++revision;
            render();
            java.util.function.Consumer<com.freddyold.fstaffcore.storage.ReportRepository.Page> loaded=result->{
                if (!active() || revision!=generation || !view.equals(viewKey())) return;
                busy=false;
                failed=result==null;
                if (!failed) {
                    page=result.number();
                    pages=result.pages();
                    total=result.total();
                    slots.clear();
                    for (int i=0;i<result.tickets().size();i++) slots.put(GuiPage.slot(i),result.tickets().get(i));
                    snapshot=viewKey();
                }
                render();
            };
            long cutoff=view.recency().cutoff(System.currentTimeMillis());
            if (target==null) plugin.storage().reportPage(view.state(),view.oldest(),view.query(),view.page(),
                    cutoff,view.bookmarks(),loaded);
            else plugin.storage().reportPage(view.state(),view.oldest(),view.query(),view.page(),
                    cutoff,view.bookmarks(),target,loaded);
        }

        void render() {
            var next=Bukkit.createInventory(this,54);
            next.setItem(BACK_SLOT,ItemBuilder.of(Material.ARROW,selected==null || busy ? (returnToHistory==null ? nav("back") : text("back-history")) : text(decision==null ? "back-inbox" : "back-case")));
            next.setItem(CLOSE_SLOT,ItemBuilder.of(Material.BARRIER,plugin.lang().text(viewer,"dashboard.close")));
            if ((busy || failed) && (selected!=null || !hasPageSnapshot())) {
                next.setItem(FIRST_LOAD_RETRY_SLOT,ItemBuilder.of(busy?Material.CLOCK:Material.REDSTONE_TORCH,
                        text(busy?"loading":"retry")));
            } else if (selected==null) {
                var stateIcon=switch (state) {
                    case PENDING -> Material.BELL;
                    case RESOLVED -> Material.LIME_DYE;
                    case DISMISSED -> Material.GRAY_DYE;
                };
                if (target==null) next.setItem(MARK_CASE_SLOT,ItemBuilder.of(Material.CLOCK,plugin.lang().text(viewer,"tracking.button")));
                next.setItem(SAVED_VIEW_SLOT,ItemBuilder.of(savedOnly?Material.GOLD_INGOT:Material.BOOK,
                        feature(savedOnly?"saved-view-active":"saved-view","count",
                                Integer.toString(preferences(plugin).count(viewer.getUniqueId()))),feature("saved-view-hint")));
                next.setItem(RECENCY_SLOT,ItemBuilder.of(Material.RECOVERY_COMPASS,feature(recency.textKey),
                        feature("recency-hint")));
                if (hasChangedFilters()) next.setItem(RESET_SLOT,ItemBuilder.of(Material.MILK_BUCKET,
                        feature("reset"),feature("reset-hint")));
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
                if (pages>1) next.setItem(JUMP_SLOT,ItemBuilder.of(Material.FEATHER,feature("jump"),
                        feature("jump-hint","max",Integer.toString(pages))));
                String pageLabel=plugin.lang().text(viewer,"config-editor.page",
                        "page",String.valueOf(page+1),"pages",String.valueOf(pages));
                if (busy) {
                    next.setItem(REFRESH_SLOT,ItemBuilder.of(Material.COMPASS,feature("refreshing"),pageLabel));
                } else if (failed) {
                    next.setItem(REFRESH_SLOT,ItemBuilder.of(Material.REDSTONE_TORCH,feature("refresh-stale"),pageLabel));
                } else {
                    next.setItem(REFRESH_SLOT,ItemBuilder.of(Material.CLOCK,pageLabel,text("refresh"),feature("refresh-hint")));
                }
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
                    boolean saved=preferences(plugin).contains(viewer.getUniqueId(),selected.id());
                    next.setItem(MARK_CASE_SLOT,ItemBuilder.of(saved?Material.GOLD_INGOT:Material.BOOK,
                            feature(saved?"unmark":"mark"),feature("mark-hint")));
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
        show(new Screen(plugin,viewer));
    }

    static void openForTarget(FStaffCore plugin, Player viewer, UUID target, String displayName, Runnable onBack) {
        if (!StaffAuthorization.canView(viewer,"fstaffmode.use") || !StaffAuthorization.canView(viewer,"fstaffmode.logs")) return;
        show(new Screen(plugin, viewer, Objects.requireNonNull(target), displayName, onBack));
    }

    private static void show(Screen screen) {
        screen.busy=true;
        screen.render();
        screen.viewer.openInventory(screen.inventory);
        screen.reload();
    }

    @EventHandler public void onQuit(PlayerQuitEvent event) {
        var store=PREFERENCES.get(plugin);
        if (store!=null) store.forget(event.getPlayer().getUniqueId());
    }

    @EventHandler public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Screen h)) return;
        event.setCancelled(true);
        if (event.getWhoClicked()!=h.viewer || event.getClick()!=ClickType.LEFT || !h.active()) return;
        int slot=event.getRawSlot();
        if (slot<0 || slot>=54 || event.getCurrentItem()==null || GuiFrame.isDecoration(event.getCurrentItem())
                || !h.canInteract(slot)) return;
        long now=System.nanoTime();
        if (h.lastClick!=0 && now-h.lastClick<plugin.getConfig().getLong("gui.click-cooldown-ms",250)*1_000_000L) return;
        h.lastClick=now;
        int current=h.revision;
        plugin.getServer().getScheduler().runTask(plugin,()->{
            if (h.active() && current==h.revision) click(h,slot);
        });
    }

    private void click(Screen h,int slot) {
        if (!h.canInteract(slot)) return;
        if (slot==CLOSE_SLOT) { h.viewer.closeInventory(); return; }
        if (slot==BACK_SLOT) {
            if (h.decision!=null && !h.busy) { h.decision=null; h.render(); }
            else if (h.selected!=null && !h.busy) h.reload();
            else if (h.returnToHistory!=null) h.returnToHistory.run();
            else PanelGUI.openMain(plugin,h.viewer);
            return;
        }
        if (h.failed) { h.refresh(); return; }
        if (h.selected!=null) { detail(h,slot); return; }
        if (h.slots.containsKey(slot)) { h.selected=h.slots.get(slot); h.render(); return; }
        switch (slot) {
            case SAVED_VIEW_SLOT -> { h.savedOnly=!h.savedOnly; h.page=0; }
            case 2 -> { h.oldest=!h.oldest; h.page=0; }
            case 4 -> { h.state=h.state.next(); h.page=0; }
            case RECENCY_SLOT -> { h.recency=h.recency.next(); h.page=0; }
            case 6 -> { search(h); return; }
            case 7 -> { h.query=""; h.page=0; }
            case RESET_SLOT -> { h.resetFilters(); return; }
            case MARK_CASE_SLOT -> { if (h.target==null) summary(plugin,h.viewer); return; }
            case 48 -> h.page=Math.max(0,h.page-1);
            case 50 -> h.page=Math.min(h.pages-1,h.page+1);
            case REFRESH_SLOT -> { h.refresh(); return; }
            case JUMP_SLOT -> { jump(h); return; }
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
        if (slot==MARK_CASE_SLOT) {
            if (preferences(plugin).toggle(h.viewer.getUniqueId(),h.selected.id())==ReportInboxPreferences.BookmarkChange.FULL) {
                plugin.lang().send(h.viewer,"fs-inbox-features.saved-full",
                        "max",Integer.toString(ReportRepository.BOOKMARK_LIMIT));
            } else {
                h.render();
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

    private void jump(Screen h) {
        int max=h.pages;
        if (max<=1) return;
        h.viewer.closeInventory();
        plugin.lang().send(h.viewer,"fs-inbox-features.jump-prompt","max",Integer.toString(max));
        plugin.chatInput().request(h.viewer,value->{
            if (plugin.isShuttingDown() || !StaffAuthorization.canView(h.viewer,"fstaffmode.use")
                    || !GuiChatReturn.isPersonalInventory(h.viewer.getOpenInventory().getType())) return;
            String text=value.strip();
            if (!text.equalsIgnoreCase("cancel") && !text.equalsIgnoreCase("cancelar")) {
                int page=ReportInboxPreferences.pageIndex(text,max);
                if (page<0) plugin.lang().send(h.viewer,"fs-inbox-features.jump-invalid","max",Integer.toString(max));
                else h.page=page;
            }
            resume(h);
        });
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
