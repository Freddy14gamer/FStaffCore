package com.freddyold.fstaffcore.commands;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.entity.PlayerMock;
import com.freddyold.fstaffcore.FStaffCore;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class CommandFSReportTest {
    public static class OfflinePlugin extends FStaffCore {
        @Override public void installConfiguration(YamlConfiguration settings) {
            settings.set("metrics.enabled", false);
            super.installConfiguration(settings);
        }
    }

    private ServerMock server;
    private FStaffCore plugin;
    private PlayerMock staff;

    @Before public void start() {
        server = MockBukkit.mock();
        plugin = MockBukkit.loadWith(OfflinePlugin.class, getClass().getResourceAsStream("/plugin.yml"));
        staff = server.addPlayer("Staff");
        var permissions = staff.addAttachment(plugin);
        permissions.setPermission("fstaffmode.use", true);
        permissions.setPermission("fstaffmode.trainee", false);
    }

    @After public void stop() { MockBukkit.unmock(); }

    private Connection openTestDatabase() throws Exception {
        return DriverManager.getConnection("jdbc:sqlite:"
                + plugin.getDataFolder().toPath().resolve("fstaffcore.db"));
    }

    private String message(String key, String... values) {
        return PlainTextComponentSerializer.plainText().serialize(plugin.lang().chatComponent(staff, key, values));
    }

    private List<String> run(String command) throws Exception {
        assertTrue(staff.performCommand(command));
        for (int attempt = 0; attempt < 200; attempt++) {
            server.getScheduler().performOneTick();
            String first = staff.nextMessage();
            if (first != null) {
                List<String> messages = new ArrayList<>();
                messages.add(ChatColor.stripColor(first));
                for (String next = staff.nextMessage(); next != null; next = staff.nextMessage()) {
                    messages.add(ChatColor.stripColor(next));
                }
                return messages;
            }
            Thread.sleep(5);
        }
        throw new AssertionError("No response for /" + command);
    }

    @Test public void pendingListIsCappedAndResolveDistinguishesSuccessAndStale() throws Exception {
        assertEquals(List.of(message("suite.empty")), run("fs reports list"));
        try (var db = openTestDatabase();
             var insert = db.prepareStatement("""
                     INSERT INTO player_reports
                         (reporter_uuid, reporter_name, target_uuid, target_name, reason, created_at)
                     VALUES ('reporter-uuid', 'Reporter', 'target-uuid', 'Target', 'Test report', ?)
                     """)) {
            for (int i = 0; i < 12; i++) {
                insert.setLong(1, 100L + i);
                assertEquals(1, insert.executeUpdate());
            }
        }
        var messages = run("fs reports list");
        assertEquals(11, messages.size());
        assertEquals(message("suite.inbox"), messages.get(0));
        for (int i = 1; i <= 10; i++) {
            assertEquals(message("suite.chat-row", "id", Integer.toString(13 - i),
                    "author", "Reporter", "player", "Target", "reason", "Test report"), messages.get(i));
        }
        assertEquals(List.of(message("suite.usage")), run("fs reports resolve 0"));
        assertEquals(List.of(message("suite.done", "id", "12")), run("fs reports resolve 12"));
        assertEquals(List.of(message("suite.stale", "id", "12")), run("fs reports resolve 12"));
    }

    @Test public void unavailableStorageIsNotDisplayedAsEmptyOrStale() throws Exception {
        try (var db = openTestDatabase(); var change = db.createStatement()) {
            change.execute("ALTER TABLE player_reports RENAME TO unavailable_reports");
        }
        assertEquals(List.of(message("tracking.error")), run("fs reports list"));
        assertEquals(List.of(message("suite.error", "id", "1")), run("fs reports resolve 1"));
    }
}
