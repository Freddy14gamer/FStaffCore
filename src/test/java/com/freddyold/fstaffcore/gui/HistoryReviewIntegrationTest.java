package com.freddyold.fstaffcore.gui;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.inventory.InventoryMock;
import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.HistoryEntry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.permissions.PermissionAttachment;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Set;
import java.util.function.BooleanSupplier;

import static org.junit.Assert.*;

public class HistoryReviewIntegrationTest {
    private ServerMock server;
    private FStaffCore plugin;
    private Player viewer;
    private PermissionAttachment permissions;
    private UnifiedHistoryHolder history;

    public static class TestPlugin extends FStaffCore {
        @Override public void installConfiguration(YamlConfiguration settings) {
            settings.set("metrics.enabled", false);
            settings.set("gui.click-cooldown-ms", 0);
            settings.set("gui.auto-refresh.enabled", false);
            super.installConfiguration(settings);
        }
    }

    @Before public void setup() throws Exception {
        server = MockBukkit.mock(new ServerMock() {
            @Override public InventoryMock createInventory(InventoryHolder owner, int size, Component title) {
                return super.createInventory(owner, size, PlainTextComponentSerializer.plainText().serialize(title));
            }
        });
        plugin = MockBukkit.loadWith(TestPlugin.class, getClass().getResourceAsStream("/plugin.yml"));
        viewer = server.addPlayer("Reviewer");
        var target = server.addPlayer("Target");
        var other = server.addPlayer("Other");
        permissions = viewer.addAttachment(plugin);
        permissions.setPermission("fstaffmode.logs", true);
        permissions.setPermission("fstaffmode.trainee", true);

        String author = viewer.getUniqueId().toString(), uuid = target.getUniqueId().toString();
        plugin.storage().logNote(author, uuid, "For Target");
        plugin.storage().logNote(author, other.getUniqueId().toString(), "For Other");
        plugin.storage().logTrackedSanction(false, uuid, target.getName(), author, viewer.getName(),
                "Mute fixture", null, null, null, System.currentTimeMillis(), 0, null);
        UnifiedHistoryGUI.open(plugin, viewer, target);
        history = (UnifiedHistoryHolder) viewer.getOpenInventory().getTopInventory().getHolder();
        await(() -> !history.busy);
        assertFalse(history.failed);
        assertEquals(2, history.total);
    }

    @After public void stop() { MockBukkit.unmock(); }

    @Test public void controlsFilterVisibleRowsAndRenderUnfilteredPeriodSummary() throws Exception {
        click(UnifiedHistoryGUI.PERIOD);
        await(() -> !history.busy);
        assertEquals(UnifiedHistoryHolder.Period.DAY, history.period);
        click(UnifiedHistoryGUI.SORT);
        await(() -> !history.busy);
        assertTrue(history.oldestFirst);
        click(UnifiedHistoryGUI.ACTIVE);
        await(() -> !history.busy);
        assertTrue(history.activeOnly);
        assertEquals(1, history.total);
        assertEquals(HistoryEntry.Kind.MUTE, history.entries.get(10).kind());
        click(UnifiedHistoryGUI.SUMMARY);
        await(() -> !history.busy);
        assertEquals(UnifiedHistoryHolder.Stage.FILTER, history.stage);
        var summary = history.inventory.getItem(UnifiedHistoryGUI.SUMMARY);
        assertEquals(Material.BOOK, summary.getType());
        assertEquals(2, summary.getItemMeta().getLore().stream().filter(line -> line.endsWith("1")).count());
    }

    @Test public void jumpConsumesPrivateInputIgnoresFiltersAndRechecksViewPermission() throws Exception {
        click(UnifiedHistoryGUI.ACTIVE);
        await(() -> !history.busy);
        click(UnifiedHistoryGUI.JUMP);
        chat("NOTE-2");
        await(() -> !history.busy);
        assertEquals(UnifiedHistoryHolder.Stage.LIST, history.stage);

        click(UnifiedHistoryGUI.JUMP);
        chat("note-1");
        await(() -> !history.busy);
        assertEquals(UnifiedHistoryHolder.Stage.DETAIL, history.stage);
        assertEquals("For Target", history.selected.reason());
        assertEquals(-1, history.selectedIndex);
        assertFalse(history.actionsVisible);

        click(45);
        await(() -> !history.busy);
        click(UnifiedHistoryGUI.JUMP);
        permissions.setPermission("fstaffmode.logs", false);
        chat("NOTE-1");
        assertFalse(UnifiedHistoryGUI.visible(history));
        assertEquals(UnifiedHistoryHolder.Stage.LIST, history.stage);
    }

    private void click(int slot) {
        var event = new InventoryClickEvent(viewer.getOpenInventory(), InventoryType.SlotType.CONTAINER,
                slot, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
        server.getScheduler().performOneTick();
    }

    private void chat(String message) {
        assertTrue(plugin.chatInput().isPending(viewer));
        var event = new AsyncPlayerChatEvent(false, viewer, message, Set.of());
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
        server.getScheduler().performOneTick();
    }

    private void await(BooleanSupplier done) throws Exception {
        for (int attempt = 0; attempt < 200 && !done.getAsBoolean(); attempt++) {
            Thread.sleep(5);
            server.getScheduler().performOneTick();
        }
        assertTrue(done.getAsBoolean());
    }
}
