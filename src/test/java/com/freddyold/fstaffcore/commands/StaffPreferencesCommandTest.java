package com.freddyold.fstaffcore.commands;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.entity.PlayerMock;
import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.staff.StaffPreferences.Disconnect;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.permissions.PermissionAttachment;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;

public class StaffPreferencesCommandTest {
    public static class OfflinePlugin extends FStaffCore {
        @Override public void installConfiguration(YamlConfiguration settings) {
            settings.set("metrics.enabled", false);
            super.installConfiguration(settings);
        }
    }

    private FStaffCore plugin;
    private PlayerMock staff;
    private PlayerMock other;
    private PermissionAttachment permissions;
    private StaffPreferencesCommand command;

    @Before public void start() {
        var server = MockBukkit.mock();
        plugin = MockBukkit.loadWith(OfflinePlugin.class, getClass().getResourceAsStream("/plugin.yml"));
        staff = server.addPlayer("Moderator");
        other = server.addPlayer("OtherModerator");
        other.addAttachment(plugin, "fstaffmode.use", true);
        permissions = staff.addAttachment(plugin);
        permissions.setPermission("fstaffmode.use", true);
        permissions.setPermission("fstaffmode.freeze", true);
        permissions.setPermission("fstaffmode.sanciones", true);
        permissions.setPermission("fstaffmode.trainee", false);
        permissions.setPermission("fstaffmode.freeze.autoban", true);
        command = new StaffPreferencesCommand(plugin);
    }

    @After public void stop() { MockBukkit.unmock(); }

    @Test public void languageRoutesSharePersistenceAndRejectExtraArguments() {
        assertTrue(staff.performCommand("fs idioma en"));
        assertEquals("en", plugin.lang().getPlayerLanguage(staff));
        assertEquals("es", plugin.lang().getPlayerLanguage(other));
        assertTrue(staff.performCommand("fs pref idioma es"));
        assertEquals("es", plugin.lang().getPlayerLanguage(staff));
        assertTrue(staff.performCommand("fs prefs lang en OtherModerator"));
        assertTrue(staff.performCommand("fs lang no-such-language"));
        assertEquals("es", plugin.lang().getPlayerLanguage(staff));
    }

    @Test public void autoRequiresGlobalFeatureOptInAndCurrentPermission() {
        assertTrue(staff.performCommand("fs pref desconexion revision"));
        assertEquals(Disconnect.REVIEW, plugin.staffPreferences().disconnect(staff));
        assertEquals(Disconnect.INHERIT, plugin.staffPreferences().disconnect(other));
        assertTrue(staff.performCommand("fs prefs disconnect auto"));
        assertEquals(Disconnect.REVIEW, plugin.staffPreferences().disconnect(staff));
        assertTrue(command.complete(staff, new String[]{"prefs", "disconnect", "a"}).isEmpty());
        plugin.getConfig().set("freeze.disconnect-ban.enabled", true);
        assertTrue(staff.performCommand("fs prefs disconnect auto"));
        assertEquals(Disconnect.REVIEW, plugin.staffPreferences().disconnect(staff));
        plugin.getConfig().set("freeze.disconnect-ban.allow-personal-auto", true);
        permissions.setPermission("fstaffmode.freeze.autoban", false);
        assertTrue(staff.performCommand("fs prefs disconnect auto"));
        assertEquals(Disconnect.REVIEW, plugin.staffPreferences().disconnect(staff));
        permissions.setPermission("fstaffmode.freeze.autoban", true);
        assertEquals(java.util.List.of("auto"), command.complete(staff, new String[]{"prefs", "disconnect", "a"}));
        assertTrue(staff.performCommand("fs prefs disconnect auto"));
        assertEquals(Disconnect.AUTO, plugin.staffPreferences().disconnect(staff));
        assertFalse(plugin.getConfig().getBoolean("freeze.disconnect-ban.auto"));
        assertEquals(Disconnect.INHERIT, plugin.staffPreferences().disconnect(other));
    }

    @Test public void bilingualModesAreExact() {
        assertEquals(Disconnect.INHERIT, StaffPreferencesCommand.disconnectMode("heredar"));
        assertEquals(Disconnect.REVIEW, StaffPreferencesCommand.disconnectMode("REVISIÓN"));
        assertEquals(Disconnect.MANUAL, StaffPreferencesCommand.disconnectMode("manual"));
        assertEquals(Disconnect.AUTO, StaffPreferencesCommand.disconnectMode("automatic"));
        assertNull(StaffPreferencesCommand.disconnectMode("anything-else"));
    }
}
