package com.freddyold.fstaffcore.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.Assert.*;

/** Los controles no fabrican valores fuera de las reglas del archivo. */
public class ConfigControlTest {
    private ConfigurationSchema schema() throws Exception {
        try (var input = getClass().getResourceAsStream("/config.yml")) {
            var yaml = new YamlConfiguration(); yaml.load(new InputStreamReader(input, StandardCharsets.UTF_8)); return new ConfigurationSchema(yaml);
        }
    }
    @Test public void everyBooleanUsesAToggleAndEveryPositionUsesASelector() throws Exception {
        for (var setting : schema().settings()) {
            if (setting.kind() == ConfigSetting.Kind.BOOLEAN) assertEquals(ConfigControl.Type.TOGGLE, ConfigControl.type(setting));
            if (setting.path().endsWith(".slot")) assertEquals(ConfigControl.Type.POSITION, ConfigControl.type(setting));
        }
    }
    @Test public void specializedTypesAreNotSentToGenericChatInput() throws Exception {
        var schema = schema();
        assertEquals(ConfigControl.Type.NUMBER, ConfigControl.type(schema.setting("gui.auto-refresh.interval-ticks")));
        assertEquals(ConfigControl.Type.CHOICE, ConfigControl.type(schema.setting("gui.theme.frame-material")));
        assertEquals(ConfigControl.Type.CHOICE, ConfigControl.type(schema.setting("freeze-chat.mode")));
        assertEquals(ConfigControl.Type.LIST, ConfigControl.type(schema.setting("sanctions.predefined-durations")));
        assertEquals(ConfigControl.Type.RECORDS, ConfigControl.type(schema.setting("sanctions.predefined-reasons")));
        assertEquals(ConfigControl.Type.TEXT, ConfigControl.type(schema.setting("gui.panel.title")));
    }
    @Test public void numericControlsRespectLimitsAndKeepDecimalType() throws Exception {
        var schema = schema();
        assertEquals(100L, ConfigControl.adjust(schema.setting("gui.click-cooldown-ms"), 100, -10));
        assertEquals(2000L, ConfigControl.adjust(schema.setting("gui.click-cooldown-ms"), 2000, 10));
        assertEquals(45L, ConfigControl.adjust(schema.setting("gui.auto-refresh.interval-ticks"), 40, 1));
        assertEquals(31.5, ConfigControl.adjust(schema.setting("esp.max-distance-blocks"), 32.5, -1));
        assertEquals(1.0, ConfigControl.adjust(schema.setting("esp.max-distance-blocks"), 1.0, -10));
        for (var setting : schema.settings()) if (ConfigControl.type(setting) == ConfigControl.Type.NUMBER) {
            Number low = (Number) ConfigControl.adjust(setting, (Number) setting.defaultValue(), Integer.MIN_VALUE);
            Number high = (Number) ConfigControl.adjust(setting, (Number) setting.defaultValue(), Integer.MAX_VALUE);
            double[] bounds = ConfigurationSchema.range(setting.path());
            assertTrue(low.doubleValue() >= bounds[0]); assertTrue(high.doubleValue() <= bounds[1]);
        }
    }
    @Test public void positionsCannotSelectFramesOrNavigation() {
        assertEquals(List.of(0, 1, 2, 3, 4, 5, 6, 7, 8), ConfigControl.positions("kit.items.freeze.slot"));
        var panel = ConfigControl.positions("gui.panel.buttons.freeze.slot"); assertEquals(28, panel.size());
        assertTrue(panel.stream().allMatch(slot -> slot >= 10 && slot <= 43 && slot % 9 != 0 && slot % 9 != 8));
    }
    @Test public void dangerousTogglesStillRequireConfirmation() {
        for (var path : List.of("freeze.disconnect-ban.auto", "freeze.disconnect-ban.enabled", "general.staff-indicator-public")) {
            assertTrue(path, ConfigControl.needsConfirmation(path, true)); assertFalse(path, ConfigControl.needsConfirmation(path, false));
        }
        for (var path : List.of("sanctions.double-confirm-permaban", "kit.lock-inventory", "freeze.block-commands-while-frozen")) assertTrue(path, ConfigControl.needsConfirmation(path, false));
        assertFalse(ConfigControl.needsConfirmation("gui.auto-refresh.enabled", true));
    }
    @Test public void selectorsAreCompleteCachedAndMatchAcceptedModes() {
        assertEquals(List.of("direct", "radius"), ConfigControl.choices("freeze-chat.mode"));
        var materials = ConfigControl.choices("gui.theme.frame-material");
        assertTrue(materials.size() > 28); assertTrue(materials.contains("BLACK_STAINED_GLASS_PANE")); assertFalse(materials.contains("AIR"));
        assertSame(materials, ConfigControl.choices("gui.theme.frame-material"));
        assertFalse(ConfigControl.choices("esp.marker-particle").contains("REDSTONE"));
    }
}
