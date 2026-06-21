package net.espectralgames.espectralArcade.sumo;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the {@link SumoUpgrades} material-schedule + announcement logic.
 *
 * <p>Pins the 4-stage upgrade schedule documented in PLAN §4.4 so a typo in any
 * of the thresholds or materials would break the smoke test loudly.
 */
class SumoUpgradesTest {

    @Test
    void clock1To399ReturnsStick() {
        for (int c : new int[]{1, 50, 200, 399}) {
            assertEquals(Material.STICK, SumoUpgrades.chooseUpgradeForClock(c),
                    "clock=" + c + " should be STICK");
        }
    }

    @Test
    void clock400To799ReturnsBamboo() {
        for (int c : new int[]{400, 500, 700, 799}) {
            assertEquals(Material.BAMBOO, SumoUpgrades.chooseUpgradeForClock(c),
                    "clock=" + c + " should be BAMBOO");
        }
    }

    @Test
    void clock800To1199ReturnsBlazeRod() {
        for (int c : new int[]{800, 900, 1100, 1199}) {
            assertEquals(Material.BLAZE_ROD, SumoUpgrades.chooseUpgradeForClock(c),
                    "clock=" + c + " should be BLAZE_ROD");
        }
    }

    @Test
    void clock1200PlusReturnsBreezeRod() {
        for (int c : new int[]{1200, 1500, 2000, 9999}) {
            assertEquals(Material.BREEZE_ROD, SumoUpgrades.chooseUpgradeForClock(c),
                    "clock=" + c + " should be BREEZE_ROD");
        }
    }

    @Test
    void knockbackScalesWithUpgrade() {
        assertEquals(2, SumoUpgrades.knockbackForClock(100));
        assertEquals(3, SumoUpgrades.knockbackForClock(500));
        assertEquals(4, SumoUpgrades.knockbackForClock(900));
        assertEquals(5, SumoUpgrades.knockbackForClock(1500));
    }

    @Test
    void sharpnessConstantIsOne() {
        for (int c : new int[]{1, 400, 800, 1200}) {
            assertEquals(1, SumoUpgrades.sharpnessForClock(c));
        }
    }

    @Test
    void isUpgradeAnnouncementMatchesThresholds() {
        assertTrue(SumoUpgrades.isUpgradeAnnouncement(400));
        assertTrue(SumoUpgrades.isUpgradeAnnouncement(800));
        assertTrue(SumoUpgrades.isUpgradeAnnouncement(1200));
        assertFalse(SumoUpgrades.isUpgradeAnnouncement(399));
        assertFalse(SumoUpgrades.isUpgradeAnnouncement(401));
        assertFalse(SumoUpgrades.isUpgradeAnnouncement(1));
    }

    @Test
    void displayNamesMatchMaterial() {
        assertEquals(SumoUpgrades.NAME_STICK,    SumoUpgrades.displayNameForClock(1));
        assertEquals(SumoUpgrades.NAME_BAMBOO,   SumoUpgrades.displayNameForClock(400));
        assertEquals(SumoUpgrades.NAME_BLAZE_ROD, SumoUpgrades.displayNameForClock(800));
        assertEquals(SumoUpgrades.NAME_BREEZE_ROD, SumoUpgrades.displayNameForClock(1200));
    }
}