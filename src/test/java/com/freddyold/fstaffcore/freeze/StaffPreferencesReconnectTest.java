package com.freddyold.fstaffcore.freeze;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.entity.PlayerMock;
import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.staff.StaffPreferences;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.BanList;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.permissions.PermissionAttachment;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static com.freddyold.fstaffcore.staff.StaffPreferences.Disconnect.*;
import static org.junit.Assert.*;

/** Isolated synthetic staff accounts, temporary plugin folder and MockBukkit ban list. */
public class StaffPreferencesReconnectTest {
    private static final String BASE = "fstaffmode.use", FREEZE = "fstaffmode.freeze";
    private static final String SANCTIONS = "fstaffmode.sanciones", AUTOBAN = "fstaffmode.freeze.autoban";
    private static final String TRAINEE = "fstaffmode.trainee";
    private static final String DISCONNECT = "freeze.disconnect-ban.";
    private static final String CONFIRM_COMMAND = "/fs freeze-ban ";
    private ServerMock server;
    private FStaffCore plugin;
    private StaffPreferences preferences;
    private Actor lily, nico;

    public static class TestPlugin extends FStaffCore {
        @Override public void installConfiguration(YamlConfiguration settings) {
            settings.set("metrics.enabled", false);
            settings.set("general.default-language", "es");
            settings.set("freeze-scoreboard.enabled", false);
            settings.set("freeze.sound-on-freeze", "");
            settings.set("freeze.sound-on-unfreeze", "");
            settings.set("freeze.keep-on-reconnect", true);
            settings.set("freeze.give-blindness", false);
            super.installConfiguration(settings);
        }
    }

    private record Actor(PlayerMock player, PermissionAttachment access) { }

    @Before public void setup() {
        server = MockBukkit.mock();
        plugin = MockBukkit.loadWith(TestPlugin.class, getClass().getResourceAsStream("/plugin.yml"));
        preferences = plugin.staffPreferences();
        lily = actor("Lily");
        nico = actor("Nico");
    }

    @After public void cleanup() { MockBukkit.unmock(); }

    @Test public void languageAndPreferenceSurviveReconnectWithoutLeakingAcrossUUIDs() throws Exception {
        assertTrue(preferences.setLanguage(lily.player(), "en"));
        assertTrue(preferences.setDisconnect(lily.player(), MANUAL));
        assertTrue(preferences.setDisconnect(nico.player(), REVIEW));
        assertEquals("en", plugin.lang().getPlayerLanguage(lily.player()));
        assertEquals("es", plugin.lang().getPlayerLanguage(nico.player()));
        assertEquals(MANUAL, preferences.disconnect(lily.player()));
        assertEquals(REVIEW, preferences.disconnect(nico.player()));
        assertFalse(preferences.setLanguage(lily.player(), "nonexistent"));

        await(() -> Files.isRegularFile(file(lily)) && Files.isRegularFile(file(nico)));
        String nicoFile = Files.readString(file(nico));
        assertFalse(nicoFile.contains(lily.player().getUniqueId().toString()));
        assertTrue(lily.player().disconnect());
        assertTrue(lily.player().reconnect());
        await(() -> "en".equals(plugin.lang().getPlayerLanguage(lily.player()))
                && preferences.disconnect(lily.player()) == MANUAL);
        assertEquals("es", plugin.lang().getPlayerLanguage(nico.player()));
        assertEquals(REVIEW, preferences.disconnect(nico.player()));
    }

    @Test public void lossOfBasePermissionReturnsDefaultsAndErasesStoredChoices() throws Exception {
        assertTrue(preferences.setLanguage(lily.player(), "en"));
        assertTrue(preferences.setDisconnect(lily.player(), REVIEW));
        await(() -> Files.isRegularFile(file(lily)));
        lily.access().setPermission(BASE, false);
        for (int tick = 0; tick < 21; tick++) server.getScheduler().performOneTick();
        assertEquals("es", plugin.lang().getPlayerLanguage(lily.player()));
        assertEquals(INHERIT, preferences.disconnect(lily.player()));
        assertFalse(preferences.setLanguage(lily.player(), "en"));
        assertFalse(preferences.setDisconnect(lily.player(), REVIEW));
        await(() -> Files.notExists(file(lily)));

        lily.access().setPermission(BASE, true);
        assertTrue(lily.player().disconnect());
        assertTrue(lily.player().reconnect());
        assertEquals("es", plugin.lang().getPlayerLanguage(lily.player()));
        assertEquals(INHERIT, preferences.disconnect(lily.player()));
    }

    @Test public void globalDisableOverridesPersonalAutoAndPreservesTheFreezeClock() throws Exception {
        policy(true, false, true);
        assertTrue(preferences.setDisconnect(lily.player(), AUTO));
        policy(false, true, true);
        assertFalse(preferences.canAuto(lily.player()));
        assertEquals(AUTO, preferences.disconnect(lily.player()));
        var target = freeze(lily, "ClockReview");
        UUID id = target.getUniqueId();
        Long originallyStarted = starts().get(id);
        assertNotNull(originallyStarted);
        assertTrue(target.disconnect());
        assertTrue(plugin.freeze().isFrozen(target));
        assertFalse(banned(target));
        assertNull(confirmToken(lily));
        assertEquals(lily.player().getUniqueId(), plugin.freeze().frozenBy(id));
        assertEquals(originallyStarted, starts().get(id));
        readAll(target);
        assertTrue(target.reconnect());
        assertTrue(readAll(target).contains("La revisión continúa"));
        assertTrue(plugin.freeze().isFrozen(target));
        assertEquals(originallyStarted, starts().get(id));
        plugin.freeze().toggle(lily.player(), target);
        assertFalse(plugin.freeze().isFrozen(target));
        assertNull(starts().get(id));
    }

    @Test public void personalAutoIsCappedAndRoleChangesNeverTurnItIntoAnAutomaticBan() {
        policy(true, false, false);
        assertFalse(preferences.canAuto(lily.player()));
        assertFalse(preferences.setDisconnect(lily.player(), AUTO));
        policy(true, false, true);
        assertTrue(preferences.canAuto(lily.player()));
        assertTrue(preferences.setDisconnect(lily.player(), AUTO));
        policy(true, false, false);
        var capped = freeze(lily, "CappedOwner");
        assertTrue(capped.disconnect());
        assertFalse(banned(capped));
        assertNotNull(confirmToken(lily));
        assertEquals(AUTO, preferences.disconnect(lily.player()));

        policy(true, false, true);
        var recognized = freeze(lily, "ExplicitAuto");
        assertTrue(recognized.disconnect());
        assertTrue(banned(recognized));
        assertFalse(plugin.freeze().isFrozen(recognized));

        lily.access().setPermission(AUTOBAN, false);
        var revoked = freeze(lily, "RevokedAuto");
        assertTrue(revoked.disconnect());
        assertFalse(banned(revoked));
        assertNull(confirmToken(lily));
        assertEquals(REVIEW, preferences.disconnect(lily.player()));

        lily.access().setPermission(AUTOBAN, true);
        assertEquals(REVIEW, preferences.disconnect(lily.player()));
        assertTrue(preferences.setDisconnect(lily.player(), AUTO));
        lily.access().setPermission(TRAINEE, true);
        var trainee = freeze(lily, "TraineeReview");
        assertTrue(trainee.disconnect());
        assertFalse(banned(trainee));
        assertNull(confirmToken(lily));

        lily.access().setPermission(TRAINEE, false);
        lily.access().setPermission(SANCTIONS, false);
        var lostSanctions = freeze(lily, "LostSanctions");
        assertTrue(lostSanctions.disconnect());
        assertFalse(banned(lostSanctions));
        assertNull(confirmToken(lily));
    }

    @Test public void personalReviewOverridesGlobalAutoWhileOtherStaffRemainIndependent() {
        policy(true, true, false);
        assertTrue(preferences.setDisconnect(lily.player(), REVIEW));
        nico.access().setPermission(AUTOBAN, false); // INHERIT honors the administrator's explicit global policy.
        var review = freeze(lily, "ReviewOnly");
        assertTrue(review.disconnect());
        assertTrue(plugin.freeze().isFrozen(review));
        assertFalse(banned(review));
        assertNull(confirmToken(lily));

        var inherited = freeze(nico, "InheritedAuto");
        assertTrue(inherited.disconnect());
        assertTrue(banned(inherited));
        assertFalse(plugin.freeze().isFrozen(inherited));

        var offlineOwner = freeze(nico, "OfflineOwner");
        assertTrue(nico.player().disconnect());
        assertTrue(offlineOwner.disconnect());
        assertFalse(banned(offlineOwner));
        assertTrue(plugin.freeze().isFrozen(offlineOwner));
    }

    @Test public void manualConfirmationRequiresSameOwnerCurrentPermissionAndGlobalEnable() {
        policy(true, true, false);
        assertTrue(preferences.setDisconnect(lily.player(), MANUAL));
        var first = freeze(lily, "ManualFirst");
        assertTrue(first.disconnect());
        assertFalse(banned(first));
        String token = confirmToken(lily);
        assertNotNull(token);
        assertNull(confirmToken(nico));
        assertFalse(plugin.freeze().confirmDisconnectBan(nico.player(), token));
        assertFalse(banned(first));
        policy(false, true, true);
        assertFalse(plugin.freeze().confirmDisconnectBan(lily.player(), token));
        assertFalse(banned(first));

        policy(true, false, false);
        assertFalse(plugin.freeze().confirmDisconnectBan(lily.player(), token));
        var second = freeze(lily, "ManualSecond");
        assertTrue(second.disconnect());
        String revoked = confirmToken(lily);
        assertNotNull(revoked);
        lily.access().setPermission(SANCTIONS, false);
        assertFalse(plugin.freeze().confirmDisconnectBan(lily.player(), revoked));
        assertFalse(banned(second));

        lily.access().setPermission(SANCTIONS, true);
        var third = freeze(lily, "ManualThird");
        assertTrue(third.disconnect());
        String fresh = confirmToken(lily);
        assertNotNull(fresh);
        assertTrue(plugin.freeze().confirmDisconnectBan(lily.player(), fresh));
        assertTrue(banned(third));
        assertFalse(plugin.freeze().confirmDisconnectBan(lily.player(), fresh));
    }

    @Test public void reassignedFreezePermissionDoesNotReplaceSaferExplicitPreferences() {
        policy(true, true, false);
        assertTrue(preferences.setDisconnect(lily.player(), REVIEW));
        assertTrue(preferences.setDisconnect(nico.player(), MANUAL));
        lily.access().setPermission(FREEZE, false);
        nico.access().setPermission(TRAINEE, true);
        for (int tick = 0; tick < 21; tick++) server.getScheduler().performOneTick();
        lily.access().setPermission(FREEZE, true);
        nico.access().setPermission(TRAINEE, false);
        assertEquals(REVIEW, preferences.disconnect(lily.player()));
        assertEquals(MANUAL, preferences.disconnect(nico.player()));
        var review = freeze(lily, "RestoredReview");
        assertTrue(review.disconnect());
        assertNull(confirmToken(lily));
        assertFalse(banned(review));
        var manual = freeze(nico, "RestoredManual");
        assertTrue(manual.disconnect());
        assertNotNull(confirmToken(nico));
        assertFalse(banned(manual));
    }

    private Actor actor(String name) {
        var player = server.addPlayer(name);
        var access = player.addAttachment(plugin);
        for (String permission : new String[]{BASE, FREEZE, SANCTIONS, AUTOBAN}) access.setPermission(permission, true);
        access.setPermission(TRAINEE, false);
        return new Actor(player, access);
    }

    private void policy(boolean enabled, boolean globalAuto, boolean personalAuto) {
        plugin.getConfig().set(DISCONNECT + "enabled", enabled);
        plugin.getConfig().set(DISCONNECT + "auto", globalAuto);
        plugin.getConfig().set(DISCONNECT + "allow-personal-auto", personalAuto);
    }

    private PlayerMock freeze(Actor actor, String label) {
        var target = server.addPlayer(label);
        plugin.freeze().toggle(actor.player(), target);
        assertTrue(plugin.freeze().isFrozen(target));
        return target;
    }

    private boolean banned(PlayerMock target) {
        return server.getBanList(BanList.Type.NAME).isBanned(target.getName());
    }

    private Path file(Actor actor) {
        return plugin.getDataFolder().toPath().resolve("staff-preferences").resolve(actor.player().getUniqueId() + ".yml");
    }

    private String confirmToken(Actor owner) {
        String found = null;
        for (Component message; (message = owner.player().nextComponentMessage()) != null; ) {
            String token = tokenIn(message);
            if (token != null) {
                assertNull("A single quit must not generate multiple confirmations", found);
                found = token;
            }
        }
        return found;
    }

    private String tokenIn(Component root) {
        var click = root.clickEvent();
        if (click != null && click.action() == ClickEvent.Action.RUN_COMMAND && click.value().startsWith(CONFIRM_COMMAND))
            return click.value().substring(CONFIRM_COMMAND.length());
        for (Component child : root.children()) {
            String token = tokenIn(child);
            if (token != null) return token;
        }
        return null;
    }

    private String readAll(PlayerMock player) {
        StringBuilder result = new StringBuilder();
        for (String message; (message = player.nextMessage()) != null; ) result.append(message).append('\n');
        return result.toString();
    }

    // MockBukkit cannot draw Paper's blank-number scoreboard; verify the monotonic data driving its clock.
    @SuppressWarnings("unchecked")
    private Map<UUID, Long> starts() throws Exception {
        var field = FreezeScoreboardManager.class.getDeclaredField("freezeStartedAt");
        field.setAccessible(true);
        return (Map<UUID, Long>) field.get(plugin.freezeScoreboard());
    }

    private void await(BooleanSupplier condition) throws InterruptedException {
        for (int attempt = 0; attempt < 320 && !condition.getAsBoolean(); attempt++) {
            Thread.sleep(5);
            server.getScheduler().performOneTick();
        }
        assertTrue(condition.getAsBoolean());
    }
}
