package com.freddyold.fstaffcore.easteregg;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.*;

/** Comprueba que las sorpresas no vuelven a tocar permisos ni efectos del mundo. */
public class EasterEggPlanTest {
    @Test public void defaultEffectsArePrivateAndDoNotLeaveParticles() {
        var config = new YamlConfiguration();
        assertEquals(List.of(EasterEggPlan.Effect.MESSAGE, EasterEggPlan.Effect.ACTIONBAR,
                EasterEggPlan.Effect.TITLE, EasterEggPlan.Effect.SOUND), EasterEggPlan.mention(config));
        assertEquals(EasterEggPlan.mention(config), EasterEggPlan.join(config, "Freddyold"));
        assertTrue(EasterEggPlan.profileEnabled(config, "Freddyold"));
    }

    @Test public void masterSwitchDisablesEveryOptionalEntryPoint() {
        var config = new YamlConfiguration();
        config.set("easter-egg.freddyold-enabled", false);
        config.set("easter-egg.freddyold-particles-enabled", true);
        config.set("easter-egg.freddyold-console-whisper", true);
        assertTrue(EasterEggPlan.mention(config).isEmpty());
        assertTrue(EasterEggPlan.join(config, "Freddyold").isEmpty());
        assertFalse(EasterEggPlan.profileEnabled(config, "Freddyold"));
    }

    @Test public void eachCosmeticCanBeDisabledIndependently() {
        var config = new YamlConfiguration();
        for (String option : List.of("chat-message", "actionbar", "title", "sound-enabled"))
            config.set("easter-egg.freddyold-" + option, false);
        assertTrue(EasterEggPlan.mention(config).isEmpty());
        config.set("easter-egg.freddyold-particles-enabled", true);
        assertEquals(List.of(EasterEggPlan.Effect.PARTICLES), EasterEggPlan.mention(config));
        config.set("easter-egg.freddyold-console-whisper", true);
        assertEquals(List.of(EasterEggPlan.Effect.PARTICLES, EasterEggPlan.Effect.CONSOLE_NOTE), EasterEggPlan.mention(config));
    }

    @Test public void authorDetailsDoNotShowForOtherPlayersOrNearMatches() {
        var config = new YamlConfiguration();
        for (String name : List.of("OtherStaff", "Freddyold_", "Freddyold OP")) {
            assertTrue(EasterEggPlan.join(config, name).isEmpty());
            assertFalse(EasterEggPlan.profileEnabled(config, name));
        }
        assertTrue(EasterEggPlan.creator("FREDDYOLD"));
        config.set("easter-egg.freddyold-join-welcome", false);
        config.set("easter-egg.freddyold-profile-badge", false);
        assertTrue(EasterEggPlan.join(config, "Freddyold").isEmpty());
        assertFalse(EasterEggPlan.profileEnabled(config, "Freddyold"));
        assertFalse(EasterEggPlan.mention(config).isEmpty());
    }

    @Test public void mentionRemainsCaseInsensitiveForPlainOrFormattedChat() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            assertTrue(EasterEggPlan.matchesMention("Gracias a FREDDYOLD"));
            assertTrue(EasterEggPlan.matchesMention("<gold>Freddyold</gold>"));
            assertFalse(EasterEggPlan.matchesMention("otro nombre"));
            assertFalse(EasterEggPlan.matchesMention(null));
        } finally { Locale.setDefault(previous); }
    }

    @Test public void callersCannotAddAnotherEffectToThePlan() {
        try {
            EasterEggPlan.mention(new YamlConfiguration()).add(EasterEggPlan.Effect.PARTICLES);
            fail("El plan permitio agregar otro efecto.");
        } catch (UnsupportedOperationException expected) { }
    }

    @Test public void legacyRewardSettingsNeverRestoreGameplayBenefits() {
        var config = new YamlConfiguration();
        config.set("easter-egg.freddyold-resistance-level", 255);
        config.set("easter-egg.freddyold-resistance-seconds", 600);
        config.set("easter-egg.freddyold-lightning-seconds", 600);
        config.set("easter-egg.freddyold-god-prefix-days", 365);
        assertEquals(EasterEggPlan.mention(new YamlConfiguration()), EasterEggPlan.mention(config));
    }

    @Test public void compiledCosmeticsHaveNoPermissionPotionOrBroadcastSink() throws IOException {
        for (Class<?> type : List.of(FreddyoldEasterEgg.class, FreddyoldEasterEggListener.class, EasterEggManager.class, EasterEggPlan.class, EasterEggDelivery.class)) {
            String path = "/" + type.getName().replace('.', '/') + ".class";
            try (var stream = type.getResourceAsStream(path)) {
                assertNotNull(stream);
                String bytes = new String(stream.readAllBytes(), StandardCharsets.ISO_8859_1);
                for (String forbidden : List.of("LuckPermsRankProvider", "assignPlayerToRank", "assignPlayerPermission",
                        "createRank", "setPrefix", "setOp", "addAttachment", "PotionEffect", "strikeLightning", "broadcast"))
                    assertFalse(type.getSimpleName() + " conserva " + forbidden, bytes.contains(forbidden));
            }
        }
    }

    @Test public void originalPublicVoidMethodsRemainCompatible() throws Exception {
        for (String method : List.of("apply", "welcome"))
            assertEquals(void.class, FreddyoldEasterEgg.class.getMethod(method,
                    com.freddyold.fstaffcore.FStaffCore.class, org.bukkit.entity.Player.class).getReturnType());
    }

    @Test public void embeddedNamesDoNotTriggerButPunctuationStillWorks() {
        for (String text : List.of("Freddyold_", "notfreddyold", "Freddyold123", "ñFreddyold", "Freddyoldé"))
            assertFalse(text, EasterEggPlan.matchesMention(text));
        assertTrue(EasterEggPlan.matchesMention("¡Freddyold!"));
    }

    @Test public void secretPhrasesAreExactAndIgnoreCaseAndSpacing() {
        assertEquals(EasterEggPlan.Secret.COFFEE, EasterEggPlan.secret(" FREDDYOLD  café "));
        assertEquals(EasterEggPlan.Secret.COFFEE, EasterEggPlan.secret("freddyold coffee"));
        assertEquals(EasterEggPlan.Secret.BUG, EasterEggPlan.secret("Freddyold bug"));
        assertEquals(EasterEggPlan.Secret.GG, EasterEggPlan.secret("Freddyold gg"));
        assertNull(EasterEggPlan.secret("creo que Freddyold bug es raro"));
        assertNull(EasterEggPlan.secret(null));
    }

    @Test public void secretsOnlyUseSmallPrivateEffectsAndHonorSwitches() {
        var config = new YamlConfiguration();
        config.set("easter-egg.freddyold-particles-enabled", true);
        config.set("easter-egg.freddyold-console-whisper", true);
        assertEquals(List.of(EasterEggPlan.Effect.MESSAGE, EasterEggPlan.Effect.ACTIONBAR), EasterEggPlan.secretEffects(config));
        config.set("easter-egg.freddyold-secret-phrases", false);
        assertTrue(EasterEggPlan.secretEffects(config).isEmpty());
        config.set("easter-egg.freddyold-secret-phrases", true);
        config.set("easter-egg.freddyold-enabled", false);
        assertTrue(EasterEggPlan.secretEffects(config).isEmpty());
    }

    @Test public void canceledChatCannotTriggerCosmetics() throws Exception {
        var annotation = FreddyoldEasterEggListener.class.getMethod("onChat", org.bukkit.event.player.AsyncPlayerChatEvent.class)
                .getAnnotation(org.bukkit.event.EventHandler.class);
        assertTrue(annotation.ignoreCancelled());
    }
}
