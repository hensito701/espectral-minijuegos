package net.espectralgames.espectralArcade.spleef;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for the {@link SpleefFloors} clock constants and team resolver.
 *
 * <p>Pins the floor-melt timeline documented in PLAN §4.3 so a typo in the
 * constant values would break the smoke test loudly.
 */
class SpleefFloorsTest {

    @Test
    void floor1ClockIs2000() {
        assertEquals(2000, SpleefFloors.floor1Clock());
    }

    @Test
    void floor2WarningClockIs3800() {
        assertEquals(3800, SpleefFloors.floor2WarningClock());
    }

    @Test
    void floor2ClockIs4000() {
        assertEquals(4000, SpleefFloors.floor2Clock());
    }

    @Test
    void floor3WarningClockIs5000() {
        assertEquals(5000, SpleefFloors.floor3WarningClock());
    }

    @Test
    void floor3ClockIs5200() {
        assertEquals(5200, SpleefFloors.floor3Clock());
    }

    @Test
    void teamForYAt100IsSpleef1() {
        assertEquals("spleef1", SpleefFloors.teamForY(100));
    }

    @Test
    void teamForYAt99IsSpleef1() {
        assertEquals("spleef1", SpleefFloors.teamForY(99));
    }

    @Test
    void teamForYAt94IsSpleef2() {
        assertEquals("spleef2", SpleefFloors.teamForY(94));
    }

    @Test
    void teamForYAt93IsSpleef2() {
        assertEquals("spleef2", SpleefFloors.teamForY(93));
    }

    @Test
    void teamForYAt87IsSpleef3() {
        assertEquals("spleef3", SpleefFloors.teamForY(87));
    }

    @Test
    void teamForYAt50IsSpleef3() {
        assertEquals("spleef3", SpleefFloors.teamForY(50));
    }
}