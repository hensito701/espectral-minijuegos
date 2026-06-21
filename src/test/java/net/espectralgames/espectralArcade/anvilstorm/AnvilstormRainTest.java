package net.espectralgames.espectralArcade.anvilstorm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link AnvilstormRain#anvilCountForClock(int)}.
 *
 * <p>Pins the anvil-burst schedule from PLAN §4.2 (1 base + bursts at 200/400/600/800/1000).
 */
class AnvilstormRainTest {

    @Test
    void clock0Returns1() {
        assertEquals(1, AnvilstormRain.anvilCountForClock(0));
    }

    @Test
    void clock199Returns1() {
        assertEquals(1, AnvilstormRain.anvilCountForClock(199));
    }

    @Test
    void clock200Returns2() {
        assertEquals(2, AnvilstormRain.anvilCountForClock(200));
    }

    @Test
    void clock400Returns3() {
        assertEquals(3, AnvilstormRain.anvilCountForClock(400));
    }

    @Test
    void clock600Returns2() {
        assertEquals(2, AnvilstormRain.anvilCountForClock(600));
    }

    @Test
    void clock800Returns2() {
        assertEquals(2, AnvilstormRain.anvilCountForClock(800));
    }

    @Test
    void clock1000Returns3() {
        assertEquals(3, AnvilstormRain.anvilCountForClock(1000));
    }

    @Test
    void clockAbove1000Returns3() {
        assertEquals(3, AnvilstormRain.anvilCountForClock(1500));
    }

    @Test
    void burstAnnouncementMatchesThresholds() {
        assertTrue(AnvilstormRain.isBurstAnnouncement(200));
        assertTrue(AnvilstormRain.isBurstAnnouncement(400));
        assertTrue(AnvilstormRain.isBurstAnnouncement(600));
        assertTrue(AnvilstormRain.isBurstAnnouncement(800));
        assertTrue(AnvilstormRain.isBurstAnnouncement(1000));
        assertFalse(AnvilstormRain.isBurstAnnouncement(0));
        assertFalse(AnvilstormRain.isBurstAnnouncement(201));
    }

    @Test
    void announcementLangKeyResolvesAllThresholds() {
        assertEquals("more_anvils_200",  AnvilstormRain.announcementLangKey(200));
        assertEquals("more_anvils_400",  AnvilstormRain.announcementLangKey(400));
        assertEquals("more_anvils_600",  AnvilstormRain.announcementLangKey(600));
        assertEquals("more_anvils_800",  AnvilstormRain.announcementLangKey(800));
        assertEquals("more_anvils_1000", AnvilstormRain.announcementLangKey(1000));
        org.junit.jupiter.api.Assertions.assertNull(AnvilstormRain.announcementLangKey(123));
    }
}