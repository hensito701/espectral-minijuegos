package net.espectralgames.espectralArcade.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

/**
 * Immutable axis-aligned bounding box in world coordinates.
 *
 * <p>Mirrors the datapack's {@code [min x, min y, min z, max x, max y, max z]}
 * selection volume. {@link #contains(Location)} checks world identity and
 * x/y/z against {@code min .. min+size} inclusive on the lower bound and
 * {@code min .. min+size} inclusive on the upper bound (matching Paper's
 * {@code BoundingBox} semantics).
 */
public final class Region {

    public final int minX;
    public final int minY;
    public final int minZ;
    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    public final String worldName;

    public Region(int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ, String worldName) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.worldName = worldName;
    }

    public static Region of(int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ, String worldName) {
        return new Region(minX, minY, minZ, sizeX, sizeY, sizeZ, worldName);
    }

    public int maxX() {
        return minX + sizeX - 1;
    }

    public int maxY() {
        return minY + sizeY - 1;
    }

    public int maxZ() {
        return minZ + sizeZ - 1;
    }
    public String getWorldName() { return worldName; }

    public int centerX() {
        return minX + sizeX / 2;
    }

    public int centerZ() {
        return minZ + sizeZ / 2;
    }

    public int volume() {
        return sizeX * sizeY * sizeZ;
    }

    public boolean contains(Location loc) {
        if (loc == null || loc.getWorld() == null) return false;
        if (!loc.getWorld().getName().equals(worldName)) return false;
        int x = loc.getBlockX();
        int y = loc.getBlockY();
        int z = loc.getBlockZ();
        return x >= minX && x <= maxX()
                && y >= minY && y <= maxY()
                && z >= minZ && z <= maxZ();
    }

    /**
     * Build a {@link Location} at the horizontal center on top of the box's lower y bound.
     *
     * <p>The returned {@code y} is {@code minY} (not {@code minY + sizeY}) — matches the
     * datapack convention of teleporting "to the floor" of a region.
     */
    public @Nullable Location center(String worldName) {
        World w = Bukkit.getWorld(worldName);
        if (w == null) return null;
        return new Location(w, centerX() + 0.5, minY, centerZ() + 0.5);
    }
}
