package net.espectralgames.espectralArcade.util;

import java.util.List;

/**
 * Pure-function helper for {@link Spreadplayers}.
 *
 * <p>Extracted into a no-Bukkit-dependency class so the spread algorithm can be
 * unit-tested without spinning up a Paper server. Used by
 * {@code SpreadplayersUnitTest} (see src/test).
 */
public final class SpreadplayersMath {

    private SpreadplayersMath() {}

    /**
     * Test whether a candidate (x, z) is a valid placement for a new player.
     *
     * <p>Valid means:
     * <ol>
     *   <li>Within (cx - max, cx + max) on the X axis.</li>
     *   <li>Within (cz - max, cz + max) on the Z axis.</li>
     *   <li>At least {@code minDist} away from every entry in {@code placed} (Euclidean).</li>
     * </ol>
     *
     * @param cx center X (datapack's spreadplayers X arg)
     * @param cz center Z (datapack's spreadplayers Z arg)
     * @param max maxDistance — the half-side of the spread box
     * @param minDist minDistance — minimum separation between any two placed players
     * @param x candidate X
     * @param z candidate Z
     * @param placed existing placements (as {x, z} pairs)
     * @return true if the candidate passes both checks
     */
    public static boolean isValid(double cx, double cz, double max, double minDist,
                                  double x, double z, List<double[]> placed) {
        if (x < cx - max || x > cx + max) return false;
        if (z < cz - max || z > cz + max) return false;
        for (double[] p : placed) {
            double dx = p[0] - x;
            double dz = p[1] - z;
            if ((dx * dx + dz * dz) < (minDist * minDist)) return false;
        }
        return true;
    }

    /**
     * Alias for {@link #isValid(double, double, double, double, double, double, List)}
     * with the parameter order matching the test's call sites:
     * {@code isValidCandidate(x, z, placed, minDist, cx, cz, max)}.
     */
    public static boolean isValidCandidate(double x, double z, List<double[]> placed,
                                          double minDist, double cx, double cz, double max) {
        return isValid(cx, cz, max, minDist, x, z, placed);
    }
}
