package com.freddyold.fstaffcore.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.Assert.*;

/** El bloque conserva su arte y usa datos reales como texto, nunca como etiquetas. */
public class StartupBannerTest {
    private String plain(Component value) { return PlainTextComponentSerializer.plainText().serialize(value); }
    private boolean hasClick(Component value) {
        return value.clickEvent() != null || value.children().stream().anyMatch(this::hasClick);
    }
    @Test public void metadataCannotIntroduceClicksOrNewFormat() {
        String injected = "<click:run_command:/op bad>Server</click>";
        var rendered = StartupBanner.render(List.of("<green>FStaffCore v{version} | {server}"), true, "version", "1.0.3", "server", injected);
        assertTrue(plain(rendered.get(0)).contains(injected)); assertFalse(hasClick(rendered.get(0)));
    }
    @Test public void plainModeHasNoColorCodesAndKeepsAllLines() {
        var rendered = StartupBanner.render(List.of("<gold>====", "<green>v{version}"), false, "version", "1.0.3");
        assertEquals(2, rendered.size()); assertEquals(Component.text("===="), rendered.get(0));
        assertEquals(Component.text("v1.0.3"), rendered.get(1));
    }
    @Test public void invalidCustomFormattingDoesNotAbortTheBanner() {
        var rendered = StartupBanner.render(List.of("<color:#invalid>Broken", "<green>ACTIVO"), true);
        assertEquals(2, rendered.size()); assertFalse(plain(rendered.get(0)).isBlank());
        assertEquals("ACTIVO", plain(rendered.get(1)));
    }
    @Test public void bundledBannerKeepsAsciiAndReplacesEveryMetadataValue() throws Exception {
        try (var stream = getClass().getResourceAsStream("/config.yml")) {
            var cfg = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
            assertTrue(cfg.getBoolean("gui.history.glow-selected")); assertEquals(48, cfg.getInt("gui.history.lore-line-width"));
            var rendered = StartupBanner.render(cfg.getStringList("console.startup-banner"), true,
                    "version", "1.0.3", "startup_ms", "42", "server", "Paper", "minecraft", "1.20.4", "java", "17",
                    "storage", "SQLite", "ranks", "Standalone", "placeholderapi", "No instalado");
            String text = String.join("\n", rendered.stream().map(this::plain).toList());
            assertTrue(text.contains("FStaffCore v1.0.3")); assertTrue(text.contains("42 ms"));
            assertTrue(text.contains("\\___ \\| |")); assertTrue(text.contains("|____/ \\____|"));
            assertFalse(text.contains("{version}")); assertFalse(text.contains("[FStaffCore] [FStaffCore]"));
        }
    }
    @Test public void bothLanguagesContainStyledTitlesStatesAndCancelledExpiry() throws Exception {
        for (String language : new String[]{"es", "en"}) try (var stream = getClass().getResourceAsStream("/lang/" + language + ".yml")) {
            var cfg = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
            for (String kind : new String[]{"ban", "mute", "kick", "note"}) {
                String title = cfg.getString("history.presentation.entry-title-" + kind);
                assertNotNull(title); assertFalse(plain(StartupBanner.render(List.of(title), true, "id", "1").get(0)).isBlank());
            }
            assertTrue(cfg.getString("history.presentation.status-active").contains("<red>"));
            assertTrue(cfg.getString("history.presentation.status-revoked").contains("<green>"));
            assertTrue(cfg.getString("history.presentation.status-expired").contains("<gold>"));
            assertNotNull(cfg.getString("history.presentation.expiry-cancelled"));
            assertNotNull(cfg.getString("history.refresh-hint"));
        }
    }
}
