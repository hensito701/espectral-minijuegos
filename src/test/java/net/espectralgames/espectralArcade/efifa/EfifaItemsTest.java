package net.espectralgames.espectralArcade.efifa;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for {@link EfifaItems#materialForHotbar(int)}.
 *
 * <p>Slots 0, 1, 2 of the eFIFA hotbar all map to {@link Material#GOLDEN_PICKAXE}
 * (the "Regate" / "Pase" / "Tiro" pickaxes). The offhand is the Gancho rod.
 */
class EfifaItemsTest {

    @Test
    void slotZeroIsGoldenPickaxe() {
        assertEquals(Material.GOLDEN_PICKAXE, EfifaItems.materialForHotbar(0));
    }

    @Test
    void slotOneIsGoldenPickaxe() {
        assertEquals(Material.GOLDEN_PICKAXE, EfifaItems.materialForHotbar(1));
    }

    @Test
    void slotTwoIsGoldenPickaxe() {
        assertEquals(Material.GOLDEN_PICKAXE, EfifaItems.materialForHotbar(2));
    }

    @Test
    void slotConstantsMatch() {
        // Defensive: ensure SLOT_* constants are 0/1/2 so the tests above are
        // testing the actual gameplay slot indices.
        assertEquals(0, EfifaItems.SLOT_REGATE);
        assertEquals(1, EfifaItems.SLOT_PASE);
        assertEquals(2, EfifaItems.SLOT_TIRO);
    }

    @Test
    void outOfRangeSlotReturnsAir() {
        // Defensive default — an invalid slot should not return a pickaxe.
        assertEquals(Material.AIR, EfifaItems.materialForHotbar(8));
        assertEquals(Material.AIR, EfifaItems.materialForHotbar(-1));
    }
}
