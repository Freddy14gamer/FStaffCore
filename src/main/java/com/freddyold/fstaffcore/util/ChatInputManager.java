package com.freddyold.fstaffcore.util;

import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Captures a player's next chat message as input for a GUI flow, instead
 * of them typing in a text box that doesn't exist in Minecraft inventories.
 * Used by both the sanctions GUI (custom reason) and the rank creator
 * (rank name, prefix, permission nodes) - one mechanism, not two.
 */
public class ChatInputManager {

    private record Pending(Player actor, Consumer<String> consumer, java.util.concurrent.atomic.AtomicBoolean dispatched) { }
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public void request(Player player, Consumer<String> onInput) {
        pending.put(player.getUniqueId(), new Pending(player, onInput, new java.util.concurrent.atomic.AtomicBoolean()));
    }

    public void requestAuthorized(Player player, String permission, Consumer<String> onInput) {
        request(player, text -> {
            if (StaffAuthorization.canExecute(player, permission)) {
                onInput.accept(text);
            }
        });
    }

    public boolean isPending(Player player) {
        Pending input = pending.get(player.getUniqueId());
        return input != null && input.actor() == player && !input.dispatched().get();
    }

    /** Returns true if this message was consumed as pending input. */
    public boolean handle(Player player, String message) {
        Consumer<String> consumer = take(player);
        if (consumer == null) return false;
        consumer.accept(message);
        return true;
    }

    public Consumer<String> take(Player player) {
        Pending input = pending.get(player.getUniqueId());
        if (input == null || input.actor() != player
                || !input.dispatched().compareAndSet(false, true)) {
            return null;
        }
        // La respuesta puede estar en cola cuando el staff abre otra pantalla o cancela.
        return text -> {
            if (pending.remove(player.getUniqueId(), input) && StaffAuthorization.sameSession(player)) input.consumer().accept(text);
        };
    }

    public void cancel(Player player) {
        pending.remove(player.getUniqueId());
    }
}
