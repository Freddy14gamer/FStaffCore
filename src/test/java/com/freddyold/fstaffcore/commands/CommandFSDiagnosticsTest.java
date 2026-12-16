package com.freddyold.fstaffcore.commands;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.entity.PlayerMock;
import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.StorageManager;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.permissions.PermissionAttachment;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

import static org.junit.Assert.*;

public class CommandFSDiagnosticsTest {
    public static class OfflinePlugin extends FStaffCore {
        @Override public void installConfiguration(YamlConfiguration settings) {
            settings.set("metrics.enabled", false);
            super.installConfiguration(settings);
        }
    }

    private ServerMock server;
    private FStaffCore plugin;
    private PlayerMock staff;
    private PermissionAttachment permissions;

    @Before public void start() {
        server = MockBukkit.mock();
        plugin = MockBukkit.loadWith(OfflinePlugin.class, getClass().getResourceAsStream("/plugin.yml"));
        staff = server.addPlayer("Staff");
        permissions = staff.addAttachment(plugin);
        permissions.setPermission("fstaffmode.use", true);
        permissions.setPermission("fstaffmode.diagnostics", true);
    }

    @After public void stop() { MockBukkit.unmock(); }

    @Test public void commandKeepsExistingChecksAndReportsLiveProbeOnLaterTick() throws Exception {
        assertTrue(staff.performCommand("fs diagnostics"));
        var initial = drain();
        assertTrue(initial.contains(message("config-editor.diag-title")));
        assertTrue(initial.stream().anyMatch(line -> fieldPattern("diag-server-uptime", "duration", "[0-9dhms ]+").matcher(line).matches()));
        assertTrue(initial.stream().anyMatch(line -> fieldPattern("diag-plugin-uptime", "duration", "[0-9dhms ]+").matcher(line).matches()));
        assertTrue(initial.stream().anyMatch(line -> fieldPattern("diag-db-queue", "count", "\\d+").matcher(line).matches()));
        assertFalse(initial.stream().anyMatch(line -> fieldPattern("diag-db-probe-ok", "ms", "\\d+").matcher(line).matches()));
        assertFalse(initial.contains(storageStatus("diag-ready")));
        assertFalse(initial.contains(message("config-editor.diag-ok")));

        awaitProbeQueue();
        var result = drain();
        assertEquals(1L, result.stream().filter(line -> fieldPattern("diag-db-probe-ok", "ms", "\\d+").matcher(line).matches()).count());
        assertTrue(result.contains(storageStatus("diag-ready")));
        assertTrue(result.contains(message("config-editor.diag-ok")));
    }

    @Test public void liveProbeReportsErrorEvenWhenStartupWasSuccessful() throws Exception {
        assertTrue(plugin.storage().isReady());
        awaitProbeQueue();
        // Fault injection confined to the temporary database created by MockBukkit.
        var field = StorageManager.class.getDeclaredField("connection");
        field.setAccessible(true);
        var connection = (Connection) field.get(plugin.storage());
        field.set(plugin.storage(), null);
        try {
            assertTrue(staff.performCommand("fs diag"));
            var initial = drain();
            assertTrue(initial.contains(message("config-editor.diag-title")));
            assertFalse(initial.contains(storageStatus("diag-ready")));
            assertFalse(initial.contains(message("config-editor.diag-ok")));
            awaitProbeQueue();
            assertEquals(List.of(storageStatus("diag-failed"), message("config-editor.diag-db-probe-error"),
                    message("config-editor.diag-errors")), drain());
        } finally {
            field.set(plugin.storage(), connection);
        }
    }

    @Test public void pendingProbeDoesNotReplyAfterDiagnosticsPermissionIsRevoked() throws Exception {
        assertTrue(staff.performCommand("fs diagnostics"));
        assertTrue(drain().contains(message("config-editor.diag-title")));
        permissions.setPermission("fstaffmode.diagnostics", false);

        awaitProbeQueue();
        assertTrue(drain().isEmpty());
    }

    @Test public void compactContainsOnlyOneShareableLine() throws Exception {
        awaitProbeQueue();
        assertTrue(staff.performCommand("fs diag compact"));
        assertTrue(drain().isEmpty());
        awaitProbeQueue();
        var output = drain();
        assertEquals(1, output.size());
        var expected = message("config-editor.diag-compact",
                "version", plugin.getDescription().getVersion(), "java", Runtime.version().toString(),
                "storage", PlainTextComponentSerializer.plainText().serialize(plugin.lang().component(staff, "config-editor.diag-ready")), "queued", "0", "latency", "~delay~");
        var parts = expected.split("~delay~", -1);
        assertEquals(2, parts.length);
        assertTrue(output.get(0), output.get(0).matches(Pattern.quote(parts[0]) + "\\d+ ms" + Pattern.quote(parts[1])));
        assertFalse(output.get(0).contains(plugin.getDataFolder().getAbsolutePath()));
    }

    @Test public void configReloadKeepsPluginUptimeAndFormattingUsesRealUnits() throws Exception {
        var started = FStaffCore.class.getDeclaredField("enabledAtNanos");
        started.setAccessible(true);
        long before = started.getLong(plugin);
        permissions.setPermission("fstaffmode.config", true);
        assertTrue(plugin.configuration().reload(staff).success());
        assertEquals(before, started.getLong(plugin));
        assertTrue(plugin.uptimeMillis() <= java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime());
        assertEquals("2d 3h 4m 5s", CommandFS.formatUptime(183_845_999L));
        assertEquals("1m", CommandFS.formatUptime(60_000));
        assertEquals("0s", CommandFS.formatUptime(0));
    }

    private String message(String key, String... variables) {
        return PlainTextComponentSerializer.plainText().serialize(plugin.lang().chatComponent(staff, key, variables));
    }

    private String storageStatus(String key) {
        return message("config-editor.diag-storage", "state",
                PlainTextComponentSerializer.plainText().serialize(plugin.lang().component(staff, "config-editor." + key)));
    }

    private Pattern fieldPattern(String key, String variable, String pattern) {
        String[] parts = message("config-editor." + key, variable, "~value~").split("~value~", -1);
        assertEquals(2, parts.length);
        return Pattern.compile(Pattern.quote(parts[0]) + pattern + Pattern.quote(parts[1]));
    }

    private List<String> drain() {
        var messages = new ArrayList<String>();
        for (String current = staff.nextMessage(); current != null; current = staff.nextMessage()) {
            messages.add(ChatColor.stripColor(current));
        }
        return messages;
    }

    private void awaitProbeQueue() throws InterruptedException {
        // A known completion after the command result on the same SQLite worker.
        var marker = new AtomicBoolean(false);
        plugin.storage().probeDatabase(result -> marker.set(true));
        for (int attempt = 0; attempt < 200 && !marker.get(); attempt++) {
            server.getScheduler().performOneTick();
            Thread.sleep(5);
        }
        assertTrue("SQLite worker and main-thread scheduler delivered the result.", marker.get());
    }
}
