package com.freddyold.fstaffcore.vanish;

import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

/** Reproduce el estado que dejaba el boton verde despues de apagar vanish. */
public class VanishStateTest {
    @Test public void normalButtonTurnsOffSuperVanishAsWell() {
        var state = new VanishState(); UUID player = UUID.randomUUID();
        assertTrue(state.toggleSuper(player)); assertTrue(state.hidden(player));
        assertFalse(state.toggle(player)); assertFalse(state.hidden(player)); assertFalse(state.superHidden(player));
        assertTrue(state.empty());
    }
    @Test public void bothTiersAreClearedWithoutAffectingAnotherPlayer() {
        var state = new VanishState(); UUID player = UUID.randomUUID(), other = UUID.randomUUID();
        state.toggle(player); state.toggleSuper(player); state.toggle(other);
        assertFalse(state.toggle(player)); assertFalse(state.hidden(player)); assertTrue(state.hidden(other));
        assertEquals(1, state.normalCount()); assertEquals(0, state.superCount());
    }
    @Test public void togglingSuperOffPreservesAnExistingNormalVanish() {
        var state = new VanishState(); UUID player = UUID.randomUUID();
        state.toggle(player); state.toggleSuper(player); assertFalse(state.toggleSuper(player));
        assertTrue(state.hidden(player)); assertFalse(state.superHidden(player));
        state.clear(player); assertTrue(state.empty());
    }
}
