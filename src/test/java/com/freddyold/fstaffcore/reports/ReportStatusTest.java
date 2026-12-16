package com.freddyold.fstaffcore.reports;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.entity.PlayerMock;
import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.storage.ReportRepository.State;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.DriverManager;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.Assert.*;

public class ReportStatusTest {
    public static class OfflinePlugin extends FStaffCore {
        @Override public void installConfiguration(YamlConfiguration settings) {
            settings.set("metrics.enabled", false);
            super.installConfiguration(settings);
        }
    }

    private ServerMock server;
    private FStaffCore plugin;
    private PlayerMock reporter;
    private PlayerMock other;

    @Before public void start() {
        server = MockBukkit.mock();
        plugin = MockBukkit.loadWith(OfflinePlugin.class, getClass().getResourceAsStream("/plugin.yml"));
        reporter = server.addPlayer("Reporter");
        other = server.addPlayer("Other");
    }

    @After public void stop() { MockBukkit.unmock(); }

    private void await(BooleanSupplier done) throws Exception {
        for (int i = 0; i < 200 && !done.getAsBoolean(); i++) {
            Thread.sleep(5);
            server.getScheduler().performOneTick();
        }
        assertTrue("Timed out waiting for the report callback", done.getAsBoolean());
    }

    private int submit(PlayerMock author, String target) throws Exception {
        var id = new AtomicInteger();
        // Deliberately identical stored names to ensure the command stays scoped by UUID.
        plugin.storage().logReport(author.getUniqueId().toString(), "SharedName", UUID.randomUUID().toString(),
                target, "Private reason", id::set);
        await(() -> id.get() != 0);
        assertTrue(id.get() > 0);
        return id.get();
    }

    private Component nextMessage(PlayerMock player) throws Exception {
        for (int i = 0; i < 200; i++) {
            var message = player.nextComponentMessage();
            if (message != null) return message;
            Thread.sleep(5);
            server.getScheduler().performOneTick();
        }
        throw new AssertionError("Timed out waiting for the receipt message");
    }

    private Component localized(PlayerMock player, String key, String... placeholders) {
        return plugin.lang().chatComponent(player, "tracking." + key, placeholders);
    }

    private boolean hasClick(Component message) {
        return message.clickEvent() != null || message.children().stream().anyMatch(this::hasClick);
    }

    @Test public void eitherListCommandLinksOnlyToOwnedReceiptsAndDetailDoesNotLinkBack() throws Exception {
        var target = "Target<click:run_command:'/op Other'>";
        int ownId = submit(reporter, target);
        int otherId = submit(other, "OtherTarget");
        var receipt = localized(reporter, "pending", "id", Integer.toString(ownId), "player", target);
        var click = ClickEvent.runCommand("/myreports " + ownId);
        assertFalse(hasClick(receipt));
        assertTrue(PlainTextComponentSerializer.plainText().serialize(receipt).contains(target));

        for (String alias : List.of("myreports", "misreportes")) {
            assertTrue(reporter.performCommand(alias));
            assertEquals(localized(reporter, "mine"), nextMessage(reporter));
            assertEquals(receipt.clickEvent(click), nextMessage(reporter));
            assertNull(reporter.nextComponentMessage());
        }

        assertTrue(reporter.performCommand(click.value().substring(1)));
        assertEquals(localized(reporter, "detail-heading", "id", Integer.toString(ownId)), nextMessage(reporter));
        assertEquals(receipt, nextMessage(reporter));
        var date = nextMessage(reporter);
        assertTrue(PlainTextComponentSerializer.plainText().serialize(date).contains("UTC"));
        assertFalse(hasClick(date));
        assertEquals(localized(reporter, "detail-pending"), nextMessage(reporter));
        assertNull(reporter.nextComponentMessage());

        assertTrue(reporter.performCommand("misreportes #" + otherId));
        assertEquals(localized(reporter, "none"), nextMessage(reporter));
        assertTrue(other.performCommand(click.value().substring(1)));
        assertEquals(localized(other, "none"), nextMessage(other));
    }

    @Test public void bothDecisionNotificationsLinkOnlyToTheOwnersReceipt() throws Exception {
        for (State state : List.of(State.RESOLVED, State.DISMISSED)) {
            int id = submit(reporter, "Target");
            var changed = new AtomicReference<Boolean>();
            plugin.storage().decideReport(id, "Private moderator", state, changed::set);
            await(() -> changed.get() != null);
            assertTrue(changed.get());
            var idText = Integer.toString(id);
            var click = ClickEvent.runCommand("/myreports " + idText);
            var notification = localized(reporter, state == State.RESOLVED ? "closed" : "rejected", "id", idText);
            assertEquals(notification.clickEvent(click), nextMessage(reporter));
            assertNull(other.nextComponentMessage());

            assertTrue(reporter.performCommand(click.value().substring(1)));
            assertEquals(localized(reporter, "detail-heading", "id", idText), nextMessage(reporter));
            var name = state == State.RESOLVED ? "resolved" : "dismissed";
            var receipt = localized(reporter, name,
                    "id", idText, "player", "Target");
            assertEquals(receipt, nextMessage(reporter));
            assertFalse(hasClick(receipt));
            assertFalse(hasClick(nextMessage(reporter))); // Only safe submission date/age.
            assertEquals(localized(reporter, "detail-" + name), nextMessage(reporter));
        }
    }

    @Test public void paginationAndFiltersUseBoundedPersonalHistoryAndCounts() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:"
                + plugin.getDataFolder().toPath().resolve("fstaffcore.db"));
             var insert = db.prepareStatement("""
                     INSERT INTO player_reports
                         (id, reporter_uuid, reporter_name, target_uuid, target_name, reason, created_at, resolved, resolved_by)
                     VALUES (?, ?, 'SharedName', ?, ?, 'Private reason', 0, ?, 'Private moderator')
                     """)) {
            for (int id = 1; id <= 14; id++) {
                insert.setInt(1, id);
                insert.setString(2, (id == 14 ? other : reporter).getUniqueId().toString());
                insert.setString(3, UUID.randomUUID().toString());
                insert.setString(4, "Target" + id);
                insert.setInt(5, id == 12 ? 0 : id == 13 ? 2 : 1);
                assertEquals(1, insert.executeUpdate());
            }
        }

        assertTrue(reporter.performCommand("misreportes estado resuelto"));
        assertEquals(localized(reporter, "page-heading", "filter",
                plugin.lang().text(reporter, "tracking.state-resolved"), "page", "1"), nextMessage(reporter));
        for (int id = 11; id >= 2; id--) assertRow("resolved", id);
        var next = nextMessage(reporter);
        assertEquals(ClickEvent.runCommand("/myreports status resolved 2"), next.clickEvent());
        assertNull(reporter.nextComponentMessage());
        assertTrue(reporter.performCommand(next.clickEvent().value().substring(1)));
        assertEquals(localized(reporter, "page-heading", "filter",
                plugin.lang().text(reporter, "tracking.state-resolved"), "page", "2"), nextMessage(reporter));
        assertRow("resolved", 1);
        assertEquals(ClickEvent.runCommand("/myreports status resolved 1"), nextMessage(reporter).clickEvent());
        assertNull(reporter.nextComponentMessage());

        assertTrue(reporter.performCommand("myreports page 2"));
        assertEquals(localized(reporter, "page-heading", "filter",
                plugin.lang().text(reporter, "tracking.filter-all"), "page", "2"), nextMessage(reporter));
        for (int id = 3; id >= 1; id--) assertRow("resolved", id);
        assertEquals(ClickEvent.runCommand("/myreports page 1"), nextMessage(reporter).clickEvent());
        assertNull(reporter.nextComponentMessage());

        assertTrue(reporter.performCommand("misreportes resumen"));
        assertEquals(localized(reporter, "personal-summary", "pending", "1", "resolved", "11", "dismissed", "1"),
                nextMessage(reporter));
        assertTrue(other.performCommand("myreports summary"));
        assertEquals(localized(other, "personal-summary", "pending", "0", "resolved", "1", "dismissed", "0"),
                nextMessage(other));

        assertTrue(reporter.performCommand("myreports page 1001"));
        assertEquals(localized(reporter, "usage"), nextMessage(reporter));
        assertEquals(localized(reporter, "usage-navigation"), nextMessage(reporter));
        assertTrue(reporter.performCommand("myreports status pending 0"));
        assertEquals(localized(reporter, "usage"), nextMessage(reporter));
        assertEquals(localized(reporter, "usage-navigation"), nextMessage(reporter));

        assertTrue(reporter.performCommand("misreportes #1"));
        assertEquals(localized(reporter, "detail-heading", "id", "1"), nextMessage(reporter));
        assertEquals(localized(reporter, "resolved", "id", "1", "player", "Target1"), nextMessage(reporter));
        assertEquals(localized(reporter, "detail-date-unknown"), nextMessage(reporter));
        assertEquals(localized(reporter, "detail-resolved"), nextMessage(reporter));
    }

    private void assertRow(String state, int id) throws Exception {
        var raw = localized(reporter, state, "id", Integer.toString(id), "player", "Target" + id);
        assertEquals(raw.clickEvent(ClickEvent.runCommand("/myreports " + id)), nextMessage(reporter));
    }
}
