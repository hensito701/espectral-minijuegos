package net.espectralgames.espectralArcade.util;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link Region}.
 * <p>
 * Verifies axis-aligned containment, world-name gating, derived geometry
 * (center, volume, max extents), and the inclusive upper bound semantics
 * (i.e. minX + sizeX - 1).
 */
class RegionTest {

    private static final String WORLD_NAME = "minijuegos";

    private static World mockWorld(String name) {
        World w = mock(World.class);
        when(w.getName()).thenReturn(name);
        return w;
    }

    @Test
    void containsReturnsTrueForInsideLocation() {
        World w = mockWorld(WORLD_NAME);
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);

        assertTrue(r.contains(new Location(w, 0, 5, 0)));
    }

    @Test
    void containsReturnsFalseForOutOfXRange() {
        World w = mockWorld(WORLD_NAME);
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);

        assertFalse(r.contains(new Location(w, -11, 5, 0)));
    }

    @Test
    void containsReturnsFalseForOutOfZRange() {
        World w = mockWorld(WORLD_NAME);
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);

        assertFalse(r.contains(new Location(w, 0, 5, 25)));
    }

    @Test
    void containsReturnsFalseForOutOfYRange() {
        World w = mockWorld(WORLD_NAME);
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);

        assertFalse(r.contains(new Location(w, 0, 50, 0)));
    }

    @Test
    void containsReturnsFalseForOtherWorld() {
        World w = mockWorld("other");
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);

        assertFalse(r.contains(new Location(w, 0, 5, 0)));
    }

    @Test
    void containsReturnsTrueForMinCorner() {
        World w = mockWorld(WORLD_NAME);
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);

        assertTrue(r.contains(new Location(w, -10, 0, -10)));
    }

    @Test
    void containsReturnsTrueForMaxCorner() {
        World w = mockWorld(WORLD_NAME);
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);

        assertTrue(r.contains(new Location(w, 9, 9, 9)));
    }

    @Test
    void centerXIsZero() {
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);
        assertEquals(0.0, r.centerX());
    }

    @Test
    void centerZIsZero() {
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);
        assertEquals(0.0, r.centerZ());
    }

    @Test
    void volumeIsSizeXTimesSizeYTimesSizeZ() {
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);
        assertEquals(20 * 10 * 20, r.volume());
    }

    @Test
    void maxXIsMinXPlusSizeXMinusOne() {
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);
        assertEquals(9, r.maxX());
    }

    @Test
    void maxYIsMinYPlusSizeYMinusOne() {
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);
        assertEquals(9, r.maxY());
    }

    @Test
    void maxZIsMinZPlusSizeZMinusOne() {
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);
        assertEquals(9, r.maxZ());
    }

    @Test
    void getWorldNameReturnsConstructorArgument() {
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);
        assertEquals(WORLD_NAME, r.getWorldName());
    }

    @Test
    void containsReturnsFalseForNullWorld() {
        Region r = Region.of(-10, 0, -10, 20, 10, 20, WORLD_NAME);
        assertFalse(r.contains(new Location(null, 0, 5, 0)));
    }
}