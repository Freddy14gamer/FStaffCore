package com.freddyold.fstaffcore.gui;

import be.seeseemelk.mockbukkit.MockBukkit;
import com.freddyold.fstaffcore.FStaffCore;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.inventory.InventoryMock;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.InventoryHolder;
import org.junit.After;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import java.util.function.BooleanSupplier;
import com.freddyold.fstaffcore.storage.ReportRepository.State;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;

public class MenuIntegrationTest {
    // MockBukkit 3.85 implementa la firma con String, pero no con Component.
    private static class MenuServer extends ServerMock {
        @Override public InventoryMock createInventory(InventoryHolder owner,int size,Component title) {
            return super.createInventory(owner,size,PlainTextComponentSerializer.plainText().serialize(title));
        }
    }
    @After public void stop() { MockBukkit.unmock(); }

    public static class OfflinePlugin extends FStaffCore {
        @Override public void installConfiguration(YamlConfiguration settings) {
            settings.set("metrics.enabled",false);
            settings.set("gui.click-cooldown-ms",0);
            super.installConfiguration(settings);
        }
    }

    private void click(Player player, int slot) {
        var event=new InventoryClickEvent(player.getOpenInventory(), InventoryType.SlotType.CONTAINER,
                slot,ClickType.LEFT,InventoryAction.PICKUP_ALL);
        var server=MockBukkit.getMock();
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
        server.getScheduler().performOneTick();
    }

    private void awaitResult(BooleanSupplier done) throws InterruptedException {
        for (int i=0; i<200 && !done.getAsBoolean(); i++) {
            Thread.sleep(5);
            MockBukkit.getMock().getScheduler().performOneTick();
        }
        assertTrue(done.getAsBoolean());
    }

    @Test public void reviewReportFromSubmissionToResolution() throws Exception {
        var server=MockBukkit.mock(new MenuServer());
        var plugin=MockBukkit.loadWith(OfflinePlugin.class,getClass().getResourceAsStream("/plugin.yml"));
        var staff=server.addPlayer("Staff");
        var access=staff.addAttachment(plugin);
        access.setPermission("fstaffmode.use",true);
        access.setPermission("fstaffmode.invsee",true);
        access.setPermission("fstaffmode.logs",true);
        access.setPermission("fstaffmode.trainee",false);
        var reporter=server.addPlayer("Reporter");
        var target=server.addPlayer("Target");
        assertTrue(reporter.performCommand("report"));
        var picker=(GenericPlayerSelectorHolder)reporter.getOpenInventory().getTopInventory().getHolder();
        assertTrue(picker.publicView);
        assertFalse(picker.candidates().contains(reporter));
        assertTrue(picker.candidates().contains(target));
        reporter.closeInventory();
        assertTrue(reporter.performCommand("report Target"));
        var form=(SubmitReportGUI)reporter.getOpenInventory().getTopInventory().getHolder();
        assertNull(form.reason);
        click(reporter,15);
        assertNotNull(form.reason);
        click(reporter,SubmitReportGUI.SEND);
        PanelGUI.openMain(plugin,staff);
        click(staff,23);
        var inbox=(ReportGUI.Screen)staff.getOpenInventory().getTopInventory().getHolder();
        awaitResult(()->!inbox.busy);
        assertEquals(1,inbox.total);
        click(staff,10);
        assertEquals("Target",inbox.selected.target());
        click(staff,24);
        assertTrue(staff.getOpenInventory().getTopInventory().getHolder() instanceof InvseeGUIHolder);
        click(staff,45);
        awaitResult(()->!inbox.busy);
        assertSame(inbox,staff.getOpenInventory().getTopInventory().getHolder());
        click(staff,10);
        assertNotNull(inbox.selected);
        click(staff,20);
        var history=(UnifiedHistoryHolder)staff.getOpenInventory().getTopInventory().getHolder();
        awaitResult(()->!history.busy);
        assertFalse(history.failed);
        click(staff,45);
        awaitResult(()->!inbox.busy);
        assertSame(inbox,staff.getOpenInventory().getTopInventory().getHolder());
        click(staff,10);
        access.setPermission("fstaffmode.trainee",true);
        click(staff,42);
        assertNull(inbox.decision);
        access.setPermission("fstaffmode.trainee",false);
        assertFalse(staff.hasPermission("fstaffmode.trainee"));
        assertTrue(inbox.editable());
        assertNotNull(inbox.inventory.getItem(42));
        click(staff,42);
        assertEquals(State.RESOLVED,inbox.decision);
        assertEquals(Material.LIME_CONCRETE,inbox.inventory.getItem(40).getType());
        click(staff,42);
        assertEquals(State.RESOLVED,inbox.decision);
        click(staff,40);
        awaitResult(()->!inbox.busy);
        assertEquals(0,inbox.total);
        click(staff,4);
        awaitResult(()->!inbox.busy);
        assertEquals(1,inbox.total);
        assertEquals("Staff",inbox.slots.get(10).reviewer());
        assertEquals(State.RESOLVED,inbox.slots.get(10).state());
        staff.closeInventory();
    }

    @Test public void personalReceiptsAndRestrictedHelp() throws Exception {
        var server=MockBukkit.mock(new MenuServer());
        var plugin=MockBukkit.loadWith(OfflinePlugin.class,getClass().getResourceAsStream("/plugin.yml"));
        var alice=server.addPlayer("Alice");
        var bob=server.addPlayer("Bob");
        var target=server.addPlayer("Target");
        var staff=server.addPlayer("Moderator");
        var rights=staff.addAttachment(plugin);
        rights.setPermission("fstaffmode.use",true);
        rights.setPermission("fstaffmode.trainee",true);
        rights.setPermission("fstaffmode.sanciones",true);
        rights.setPermission("fstaffmode.config",false);
        assertTrue(staff.performCommand("fs ayuda"));
        StringBuilder text=new StringBuilder();
        for (String line=staff.nextMessage();line!=null;line=staff.nextMessage()) text.append(line);
        assertTrue(text.toString().contains("/fs panel"));
        assertFalse(text.toString().contains("/fs sanciones"));
        assertFalse(text.toString().contains("/fs config"));
        var saved=new java.util.concurrent.atomic.AtomicInteger();
        plugin.storage().logReport(alice.getUniqueId().toString(),"Alice",target.getUniqueId().toString(),
                "Target","Private",saved::set);
        awaitResult(()->saved.get()>0);
        assertTrue(bob.performCommand("myreports "+saved.get()));
        assertTrue(alice.performCommand("misreportes #"+saved.get()));
        var done=new java.util.concurrent.atomic.AtomicBoolean();
        plugin.storage().decideReport(saved.get(),"Agent",State.DISMISSED,done::set);
        awaitResult(done::get);
        StringBuilder received=new StringBuilder();
        for (String line=alice.nextMessage();line!=null;line=alice.nextMessage()) received.append(line);
        assertTrue(received.toString(),received.toString().contains("Pendiente"));
        assertTrue(received.toString().contains("descartó"));
        assertFalse(received.toString().contains("Agent"));
        assertFalse(received.toString().contains("Private"));
        StringBuilder other=new StringBuilder();
        for (String line=bob.nextMessage();line!=null;line=bob.nextMessage()) other.append(line);
        assertTrue(other.toString(),other.toString().contains("No hay reportes tuyos"));
        assertFalse(other.toString().contains("Pendiente"));
    }

    @Test public void dashboardAndPlayerPreferences() {
        var server=MockBukkit.mock(new MenuServer());
        var plugin=MockBukkit.loadWith(OfflinePlugin.class,getClass().getResourceAsStream("/plugin.yml"));
        assertTrue(plugin.isEnabled());
        assertFalse(plugin.getConfig().getBoolean("metrics.enabled"));
        var player=server.addPlayer();
        player.setOp(true);
        PanelGUI.openMain(plugin,player);
        var inv=player.getOpenInventory().getTopInventory();
        assertTrue(inv.getHolder() instanceof PanelGUIHolder);
        assertEquals(Material.BELL,inv.getItem(23).getType());
        var initial=inv.getItem(0).getType();
        server.getScheduler().performOneTick();
        assertNotEquals(initial,inv.getItem(0).getType());
        PanelGUI.refresh(plugin,(PanelGUIHolder)inv.getHolder());
        assertNotEquals(initial,inv.getItem(0).getType());
        click(player,51);
        assertFalse(plugin.menuEffects().audible(player));
        click(player,47);
        assertFalse(plugin.menuEffects().moving(player));
        assertEquals(initial,inv.getItem(0).getType());
        server.getScheduler().performTicks(15);
        assertEquals(initial,inv.getItem(0).getType());
        player.closeInventory();
    }
    @Test public void historyOpensOnlyTheSelectedPlayersReportsAndCanReturn() throws Exception {
        var server=MockBukkit.mock(new MenuServer());
        var plugin=MockBukkit.loadWith(OfflinePlugin.class,getClass().getResourceAsStream("/plugin.yml"));
        var staff=server.addPlayer("Staff");
        var access=staff.addAttachment(plugin);
        access.setPermission("fstaffmode.use",true);
        access.setPermission("fstaffmode.logs",true);
        var target=server.addPlayer("TargetOne");
        var other=server.addPlayer("TargetTwo");
        var reporter=server.addPlayer("Reporter");
        var count=new java.util.concurrent.atomic.AtomicInteger();
        plugin.storage().logReport(reporter.getUniqueId().toString(), reporter.getName(), target.getUniqueId().toString(), target.getName(), "One", id->count.incrementAndGet());
        plugin.storage().logReport(reporter.getUniqueId().toString(), reporter.getName(), other.getUniqueId().toString(), other.getName(), "Two", id->count.incrementAndGet());
        awaitResult(()->count.get()==2);
        UnifiedHistoryGUI.open(plugin, staff, target);
        var history=(UnifiedHistoryHolder)staff.getOpenInventory().getTopInventory().getHolder();
        awaitResult(()->!history.busy);
        assertEquals(Material.BELL,history.inventory.getItem(UnifiedHistoryGUI.REPORTS).getType());
        click(staff,UnifiedHistoryGUI.REPORTS);
        var scoped=(ReportGUI.Screen)staff.getOpenInventory().getTopInventory().getHolder();
        awaitResult(()->!scoped.busy);
        assertEquals(target.getUniqueId(), scoped.target);
        assertEquals(1,scoped.total);
        assertEquals(target.getName(),scoped.slots.get(10).target());
        click(staff,45);
        assertSame(history,staff.getOpenInventory().getTopInventory().getHolder());
        awaitResult(()->!history.busy);
        access.setPermission("fstaffmode.use",false);
        click(staff,UnifiedHistoryGUI.REPORTS);
        assertSame(history,staff.getOpenInventory().getTopInventory().getHolder());
    }
}
