package net.espectralgames.espectralArcade.game;

import net.espectralgames.espectralArcade.sumo.SumoUpgrades;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Minimal smoke test for the round-2 {@link MinigameGame} contract.
 *
 * <p>Round 2 doesn't yet have a fully-mockable session (ArcadeManager needs a live
 * plugin context), so we test the cross-package logic that the games delegate to:
 * the upgrade-material schedule in {@link SumoUpgrades}.
 */
class MinigameGameTest {

    @Test
    void chooseUpgradeAtClock1IsStick() {
        assertEquals(Material.STICK, SumoUpgrades.chooseUpgradeForClock(1));
    }

    @Test
    void chooseUpgradeAtClock399IsStick() {
        assertEquals(Material.STICK, SumoUpgrades.chooseUpgradeForClock(399));
    }

    @Test
    void chooseUpgradeAtClock400IsBamboo() {
        assertEquals(Material.BAMBOO, SumoUpgrades.chooseUpgradeForClock(400));
    }

    @Test
    void chooseUpgradeAtClock800IsBlazeRod() {
        assertEquals(Material.BLAZE_ROD, SumoUpgrades.chooseUpgradeForClock(800));
    }

    @Test
    void chooseUpgradeAtClock1200IsBreezeRod() {
        assertEquals(Material.BREEZE_ROD, SumoUpgrades.chooseUpgradeForClock(1200));
    }
}