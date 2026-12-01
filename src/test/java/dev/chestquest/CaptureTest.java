package dev.chestquest;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CaptureTest {
    @Test void pendingInteractionExpiresAfterBoundedWindow() {
        long start = 1_000_000_000L;
        assertFalse(Capture.expired(start, start));
        assertFalse(Capture.expired(start, start + Capture.TIMEOUT_NANOS));
        assertTrue(Capture.expired(start, start + Capture.TIMEOUT_NANOS + 1));
    }

    @Test void waypointIsLocalOnlyInMatchingDimension() {
        var key = new Storage.Key("minecraft:overworld", 0, null);
        assertTrue(Waypoint.local(key, "minecraft:overworld"));
        assertFalse(Waypoint.local(key, "minecraft:the_nether"));
    }
}
