package net.espectralgames.espectralArcade.util;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

/**
 * Manual replacement for Paper's removed {@code World.clone(Location, Location, Location)}
 * bulk copy helper.
 *
 * <p>Copy the inclusive AABB {@code [srcMin .. srcMin + (sizeX,sizeY,sizeZ) - 1]} into
 * {@code dest} (origin only — size is taken from the {@code sizeX/Y/Z} arguments to match
 * the semantics callers were passing via {@code srcMax.x - srcMin.x + 1}).
 */
public final class BlockCopy {

    private BlockCopy() {}

    /**
     * Copy a block volume.
     *
     * @param world  world containing both source and destination blocks
     * @param srcMin minimum corner of the source AABB
     * @param sizeX  number of blocks along X (>= 1)
     * @param sizeY  number of blocks along Y (>= 1)
     * @param sizeZ  number of blocks along Z (>= 1)
     * @param dest   destination origin
     */
    public static void clone(World world, Location srcMin, int sizeX, int sizeY, int sizeZ, Location dest) {
        if (world == null || srcMin == null || dest == null) return;
        if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) return;
        int sx = srcMin.getBlockX();
        int sy = srcMin.getBlockY();
        int sz = srcMin.getBlockZ();
        int dx = dest.getBlockX();
        int dy = dest.getBlockY();
        int dz = dest.getBlockZ();
        for (int x = 0; x < sizeX; x++) {
            for (int y = 0; y < sizeY; y++) {
                for (int z = 0; z < sizeZ; z++) {
                    Block src = world.getBlockAt(sx + x, sy + y, sz + z);
                    BlockData data = src.getBlockData();
                    world.getBlockAt(dx + x, dy + y, dz + z).setBlockData(data, false);
                }
            }
        }
    }
}
