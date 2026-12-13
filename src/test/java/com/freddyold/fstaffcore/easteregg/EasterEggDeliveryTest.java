package com.freddyold.fstaffcore.easteregg;

import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

/** Reproduce los cambios de sesion y ajustes mientras llega la respuesta de SQLite. */
public class EasterEggDeliveryTest extends com.freddyold.fstaffcore.RegistryTestBase {
    @Test public void disablingBeforeTheCallbackReleasesTheClaimAndAllowsRetry() {
        var config = new YamlConfiguration();
        var callbacks = new ArrayDeque<Runnable>();
        var effects = new AtomicInteger();
        var completion = new AtomicReference<Boolean>();
        callbacks.add(() -> EasterEggDelivery.deliver(true, () -> true,
                () -> { if (EasterEggPlan.mention(config).isEmpty()) return false; effects.incrementAndGet(); return true; }, completion::set));
        config.set("easter-egg.freddyold-enabled", false);
        callbacks.remove().run();
        assertEquals(Boolean.FALSE, completion.get()); assertEquals(0, effects.get());
        config.set("easter-egg.freddyold-enabled", true);
        EasterEggDelivery.deliver(true, () -> true, () -> { effects.incrementAndGet(); return true; }, completion::set);
        assertEquals(Boolean.TRUE, completion.get()); assertEquals(1, effects.get());
    }

    @Test public void reconnectCannotDeliverToAnOldPlayerObject() {
        UUID uuid = UUID.randomUUID();
        var current = new AtomicReference<Player>();
        Server server = (Server) Proxy.newProxyInstance(Server.class.getClassLoader(), new Class<?>[]{Server.class},
                (object, method, args) -> { if (method.getName().equals("getPlayer")) return current.get(); throw new UnsupportedOperationException(); });
        java.lang.reflect.InvocationHandler playerMethods = (object, method, args) -> switch (method.getName()) {
            case "isOnline" -> true;
            case "getUniqueId" -> uuid;
            case "getServer" -> server;
            default -> throw new UnsupportedOperationException();
        };
        Player old = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, playerMethods);
        Player reconnected = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, playerMethods);
        current.set(old); assertTrue(StaffAuthorization.sameSession(old));
        current.set(reconnected);
        var completion = new AtomicReference<Boolean>(); var effects = new AtomicInteger();
        EasterEggDelivery.deliver(true, () -> StaffAuthorization.sameSession(old),
                () -> { effects.incrementAndGet(); return true; }, completion::set);
        assertEquals(Boolean.FALSE, completion.get()); assertEquals(0, effects.get());
        assertTrue(StaffAuthorization.sameSession(reconnected));
    }

    @Test public void offlineBeforeTheCallbackDoesNotConsumeTheSurprise() {
        var completion = new AtomicReference<Boolean>();
        EasterEggDelivery.deliver(true, () -> false, () -> { fail("No debe presentarse sin sesion."); return true; }, completion::set);
        assertEquals(Boolean.FALSE, completion.get());
    }

    @Test public void anUnclaimedPreviousTriggerIsNeverReleasedOrPresented() {
        EasterEggDelivery.deliver(false, () -> { fail("No hay reserva propia."); return true; },
                () -> { fail("No hay reserva propia."); return true; }, delivered -> fail("No debe borrar el registro anterior."));
    }

    @Test public void unknownPresentationFailureConservativelyKeepsTheReservation() {
        var completion = new AtomicReference<Boolean>();
        try {
            EasterEggDelivery.deliver(true, () -> true, () -> { throw new IllegalStateException("No se pudo mostrar."); }, completion::set);
            fail("Se esperaba el fallo de presentacion.");
        } catch (IllegalStateException expected) { assertEquals(Boolean.TRUE, completion.get()); }
    }

    @Test public void successfulPresentationConfirmsExactlyOnce() {
        var effects = new AtomicInteger(); var completions = new AtomicInteger();
        EasterEggDelivery.deliver(true, () -> true, () -> { effects.incrementAndGet(); return true; },
                delivered -> { assertTrue(delivered); completions.incrementAndGet(); });
        assertEquals(1, effects.get()); assertEquals(1, completions.get());
    }

    @Test public void partialPresentationFailureDoesNotRepeatAlreadyShownEffects() {
        var failures = new AtomicInteger();
        assertTrue(EasterEggDelivery.present(List.of(EasterEggPlan.Effect.MESSAGE, EasterEggPlan.Effect.SOUND),
                effect -> { if (effect == EasterEggPlan.Effect.SOUND) throw new IllegalArgumentException(); return true; },
                error -> failures.incrementAndGet()));
        assertEquals(1, failures.get());
    }

    @Test public void confirmedNoPresentationReleasesTheReservation() {
        var completion = new AtomicReference<Boolean>();
        EasterEggDelivery.deliver(true, () -> true,
                () -> EasterEggDelivery.present(List.of(EasterEggPlan.Effect.SOUND),
                        effect -> false, error -> fail("No se esperaba un fallo.")), completion::set);
        assertEquals(Boolean.FALSE, completion.get());
    }

    @Test public void evenFirstUnknownPresentationFailureDoesNotRiskDoubleDelivery() {
        assertTrue(EasterEggDelivery.present(List.of(EasterEggPlan.Effect.MESSAGE),
                effect -> { throw new IllegalStateException(); }, error -> { }));
    }
}
