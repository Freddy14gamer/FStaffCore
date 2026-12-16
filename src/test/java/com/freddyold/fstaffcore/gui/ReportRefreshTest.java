package com.freddyold.fstaffcore.gui;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.inventory.InventoryMock;
import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.ReportRepository.Page;
import com.freddyold.fstaffcore.storage.ReportRepository.State;
import com.freddyold.fstaffcore.storage.ReportRepository.Ticket;
import com.freddyold.fstaffcore.storage.StorageManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayDeque;
import java.util.List;
import java.time.Duration;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.Assert.*;

public class ReportRefreshTest {
    private static final int FIRST_REPORT=10, FIRST_RETRY=22, REFRESH=49;
    private ServerMock server;
    private StagedStorage storage;
    private TestPlugin plugin;
    private Player staff;
    private PermissionAttachment permissions;

    public static class TestPlugin extends FStaffCore {
        private StorageManager staged;
        @Override public void installConfiguration(YamlConfiguration settings) {
            settings.set("metrics.enabled", false);
            settings.set("gui.click-cooldown-ms", 0);
            super.installConfiguration(settings);
        }
        @Override public StorageManager storage() { return staged==null ? super.storage() : staged; }
    }

    private record Request(State state, boolean oldest, String filter, int number, long cutoff,
                           Set<Integer> bookmarks, Consumer<Page> done) { }

    private static final class StagedStorage extends StorageManager {
        private final ArrayDeque<Request> pending=new ArrayDeque<>();
        StagedStorage(FStaffCore plugin) { super(plugin); }
        @Override public void reportPage(State state, boolean oldest, String filter,
                                         int number, long cutoff, Set<Integer> bookmarks, Consumer<Page> callback) {
            pending.add(new Request(state,oldest,filter,number,cutoff,bookmarks,callback));
        }
        Request take() { return pending.remove(); }
    }

    @Before public void setUp() {
        server=MockBukkit.mock(new ServerMock() {
            @Override public InventoryMock createInventory(InventoryHolder owner, int size, Component title) {
                return super.createInventory(owner,size,PlainTextComponentSerializer.plainText().serialize(title));
            }
        });
        plugin=MockBukkit.loadWith(TestPlugin.class,getClass().getResourceAsStream("/plugin.yml"));
        storage=new StagedStorage(plugin);
        plugin.staged=storage;
        staff=server.addPlayer("Reviewer");
        permissions=staff.addAttachment(plugin);
        permissions.setPermission("fstaffmode.use",true);
        PanelGUI.openMain(plugin,staff);
    }

    @After public void tearDown() {
        if (storage!=null) storage.close();
        MockBukkit.unmock();
    }

    private void fireClick(int slot) {
        var event=new InventoryClickEvent(staff.getOpenInventory(),InventoryType.SlotType.CONTAINER,
                slot,ClickType.LEFT,InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
    }

    private void click(int slot) {
        fireClick(slot);
        server.getScheduler().performOneTick();
    }

    private ReportGUI.Screen openInbox() {
        click(23);
        return (ReportGUI.Screen)staff.getOpenInventory().getTopInventory().getHolder();
    }

    private static Page page(int id, State state, int number, int pages, int total) {
        var ticket=new Ticket(id,"Author","target-id","Target "+id,"Reason",1000,"Staff",state);
        return new Page(List.of(ticket),number,pages,total);
    }

    @Test public void refreshRetainsTheVisiblePageAndDoesNotQueueStaleClicks() {
        var inbox=openInbox();
        storage.take().done().accept(page(1,State.PENDING,0,1,1));
        inbox.state=State.RESOLVED;
        inbox.oldest=false;
        inbox.query="Target";
        inbox.page=1;
        inbox.reload();
        storage.take().done().accept(page(2,State.RESOLVED,1,3,60));

        click(REFRESH);
        var request=storage.take();
        assertTrue(inbox.busy);
        assertEquals(State.RESOLVED,request.state());
        assertFalse(request.oldest());
        assertEquals("Target",request.filter());
        assertEquals(1,request.number());
        assertEquals(Material.COMPASS,inbox.inventory.getItem(REFRESH).getType());
        assertEquals(Material.PAPER,inbox.inventory.getItem(FIRST_REPORT).getType());
        assertEquals(2,inbox.slots.get(FIRST_REPORT).id());

        // Even if the refresh completes before the next game tick, a click on the stale row is rejected.
        fireClick(FIRST_REPORT);
        fireClick(REFRESH);
        request.done().accept(page(3,State.RESOLVED,1,3,60));
        server.getScheduler().performOneTick();
        assertNull(inbox.selected);
        assertFalse(inbox.busy);
        assertTrue(storage.pending.isEmpty());
        assertEquals(3,inbox.slots.get(FIRST_REPORT).id());
        click(FIRST_REPORT);
        assertEquals(3,inbox.selected.id());
    }

    @Test public void failedRefreshKeepsRowsReadOnlyUntilRetrySucceeds() {
        var inbox=openInbox();
        storage.take().done().accept(page(1,State.PENDING,0,1,1));
        click(REFRESH);
        storage.take().done().accept(null);

        assertTrue(inbox.failed);
        assertEquals(Material.REDSTONE_TORCH,inbox.inventory.getItem(REFRESH).getType());
        assertEquals(1,inbox.slots.get(FIRST_REPORT).id());
        click(FIRST_REPORT);
        click(4);
        assertNull(inbox.selected);
        assertEquals(State.PENDING,inbox.state);
        assertTrue(storage.pending.isEmpty());

        click(REFRESH);
        var retry=storage.take();
        assertTrue(inbox.busy);
        assertEquals(1,inbox.slots.get(FIRST_REPORT).id());
        retry.done().accept(new Page(List.of(),0,1,0));
        assertTrue(inbox.slots.isEmpty());
        assertFalse(inbox.failed);
        assertEquals(Material.CLOCK,inbox.inventory.getItem(REFRESH).getType());
    }

    @Test public void navigationDropsTheSnapshotAndFirstLoadRetryStillWorks() {
        var inbox=openInbox();
        storage.take().done().accept(page(1,State.PENDING,0,1,1));
        click(4);
        var newState=storage.take();
        assertEquals(State.RESOLVED,newState.state());
        assertTrue(inbox.slots.isEmpty());
        newState.done().accept(null);
        assertEquals(Material.REDSTONE_TORCH,inbox.inventory.getItem(FIRST_RETRY).getType());
        click(FIRST_RETRY);
        var retry=storage.take();
        assertEquals(State.RESOLVED,retry.state());
        retry.done().accept(page(2,State.RESOLVED,0,1,1));
        assertFalse(inbox.failed);
        assertEquals(2,inbox.slots.get(FIRST_REPORT).id());
    }

    @Test public void responseDoesNotRenderAfterPermissionLoss() {
        var inbox=openInbox();
        storage.take().done().accept(page(1,State.PENDING,0,1,1));
        click(REFRESH);
        var request=storage.take();
        permissions.setPermission("fstaffmode.use",false);
        request.done().accept(page(2,State.PENDING,0,1,1));
        assertEquals(1,inbox.slots.get(FIRST_REPORT).id());
        assertTrue(inbox.busy);
        click(REFRESH);
        assertTrue(storage.pending.isEmpty());
    }

    @Test public void recencyFiltersAndResetReallySendDifferentQueries() {
        var inbox=openInbox();
        var initial=storage.take();
        assertEquals(0,initial.cutoff());
        initial.done().accept(page(1,State.PENDING,0,3,70));
        inbox.state=State.RESOLVED;
        inbox.oldest=false;
        inbox.query="Target";
        inbox.page=2;
        inbox.savedOnly=true;
        inbox.reload();
        storage.take().done().accept(page(2,State.RESOLVED,2,3,70));

        long start=System.currentTimeMillis();
        click(5);
        var lastDay=storage.take();
        long end=System.currentTimeMillis();
        assertTrue(lastDay.cutoff()>=start-Duration.ofDays(1).toMillis());
        assertTrue(lastDay.cutoff()<=end-Duration.ofDays(1).toMillis());
        assertEquals(State.RESOLVED,lastDay.state());
        assertFalse(lastDay.oldest());
        assertEquals("Target",lastDay.filter());
        assertEquals(Set.of(),lastDay.bookmarks());
        assertEquals(0,lastDay.number());
        lastDay.done().accept(page(3,State.RESOLVED,0,1,1));

        click(5);
        var lastWeek=storage.take();
        assertTrue(lastWeek.cutoff()<lastDay.cutoff());
        lastWeek.done().accept(page(4,State.RESOLVED,0,1,1));
        click(8);
        var reset=storage.take();
        assertEquals(State.PENDING,reset.state());
        assertTrue(reset.oldest());
        assertEquals("",reset.filter());
        assertNull(reset.bookmarks());
        assertEquals(0,reset.cutoff());
        assertEquals(0,reset.number());
    }

    @Test public void pageJumpRejectsInvalidValuesAndUsesOneBasedInput() {
        var inbox=openInbox();
        storage.take().done().accept(page(1,State.PENDING,0,4,100));
        click(51);
        assertTrue(plugin.chatInput().handle(staff,"9999999999999999"));
        var invalid=storage.take();
        assertEquals(0,invalid.number());
        invalid.done().accept(page(1,State.PENDING,0,4,100));

        click(51);
        assertTrue(plugin.chatInput().handle(staff,"3"));
        var jump=storage.take();
        assertEquals(2,jump.number());
        jump.done().accept(page(2,State.PENDING,2,4,100));
        assertEquals(2,inbox.page);

        click(51);
        assertTrue(plugin.chatInput().handle(staff,"cancelar"));
        assertEquals(2,storage.take().number());
    }

    @Test public void bookmarksArePersonalAndClearOnDisconnect() {
        var inbox=openInbox();
        storage.take().done().accept(page(21,State.PENDING,0,1,1));
        click(FIRST_REPORT);
        click(46);
        assertEquals(Material.GOLD_INGOT,inbox.inventory.getItem(46).getType());
        click(45);
        storage.take().done().accept(page(21,State.PENDING,0,1,1));
        click(1);
        var saved=storage.take();
        assertEquals(Set.of(21),saved.bookmarks());
        saved.done().accept(page(21,State.PENDING,0,1,1));
        var firstStaff=staff;

        staff=server.addPlayer("Otro");
        staff.addAttachment(plugin).setPermission("fstaffmode.use",true);
        PanelGUI.openMain(plugin,staff);
        openInbox();
        storage.take().done().accept(page(21,State.PENDING,0,1,1));
        click(1);
        assertEquals(Set.of(),storage.take().bookmarks());

        staff=firstStaff;
        server.getPluginManager().callEvent(new PlayerQuitEvent(staff,""));
        PanelGUI.openMain(plugin,staff);
        openInbox();
        storage.take().done().accept(page(21,State.PENDING,0,1,1));
        click(1);
        assertEquals(Set.of(),storage.take().bookmarks());
    }

}
