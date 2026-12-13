package com.freddyold.fstaffcore.easteregg;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Devuelve la reserva si la sesion o los ajustes ya no permiten mostrarla. */
final class EasterEggDelivery {
    private EasterEggDelivery() { }

    static void deliver(boolean claimed, BooleanSupplier sameSession, BooleanSupplier present, Consumer<Boolean> complete) {
        if (!claimed) return;
        boolean delivered = false;
        try {
            if (sameSession.getAsBoolean()) {
                // Si un callback externo falla, no sabemos si ya mostro algo: evita repetirlo.
                delivered = true;
                delivered = present.getAsBoolean();
            }
        } finally {
            complete.accept(delivered);
        }
    }

    static boolean present(Iterable<EasterEggPlan.Effect> effects, Predicate<EasterEggPlan.Effect> show, Consumer<RuntimeException> failure) {
        boolean presented = false;
        for (EasterEggPlan.Effect effect : effects) {
            try { presented |= show.test(effect); }
            catch (RuntimeException error) {
                // Puede haber llegado un efecto antes del fallo: no lo repetimos por seguridad.
                presented = true;
                failure.accept(error);
                break;
            }
        }
        return presented;
    }
}
