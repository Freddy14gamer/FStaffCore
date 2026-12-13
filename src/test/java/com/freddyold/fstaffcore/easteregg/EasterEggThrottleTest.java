package com.freddyold.fstaffcore.easteregg;

import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class EasterEggThrottleTest {
    @Test public void repeatedMessagesWaitButOtherPlayersDoNot() {
        var throttle = new EasterEggThrottle();
        UUID player = UUID.randomUUID();
        assertTrue(throttle.accept(player, 10));
        assertFalse(throttle.accept(player, 11));
        assertTrue(throttle.accept(UUID.randomUUID(), 11));
        assertFalse(throttle.accept(player, 2_000_000_009L));
        assertTrue(throttle.accept(player, 2_000_000_010L));
    }
    @Test public void leavingReleasesTheSessionEntry() {
        var throttle = new EasterEggThrottle();
        UUID player = UUID.randomUUID();
        assertTrue(throttle.accept(player, 0));
        throttle.forget(player);
        assertTrue(throttle.accept(player, 1));
    }
}
