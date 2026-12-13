package com.freddyold.fstaffcore.vanish;

import java.util.Set;
import java.util.UUID;
import java.util.HashSet;
import java.util.concurrent.ConcurrentHashMap;

/** El boton normal apaga ambos niveles si el jugador ya esta oculto. */
public final class VanishState {
    private final Set<UUID> normal = ConcurrentHashMap.newKeySet();
    private final Set<UUID> elevated = ConcurrentHashMap.newKeySet();
    public boolean hidden(UUID uuid) { return normal.contains(uuid) || superHidden(uuid); }
    public boolean superHidden(UUID uuid) { return elevated.contains(uuid); }
    public boolean toggle(UUID uuid) {
        if (hidden(uuid)) { clear(uuid); return false; }
        normal.add(uuid); return true;
    }
    public boolean toggleSuper(UUID uuid) {
        if (elevated.remove(uuid)) return false;
        elevated.add(uuid); return true;
    }
    public void clear(UUID uuid) { normal.remove(uuid); elevated.remove(uuid); }
    public Set<UUID> hiddenPlayers() { var result = new HashSet<>(normal); result.addAll(elevated); return result; }
    public boolean empty() { return normal.isEmpty() && elevated.isEmpty(); }
    public int normalCount() { return normal.size(); }
    public int superCount() { return elevated.size(); }
}
