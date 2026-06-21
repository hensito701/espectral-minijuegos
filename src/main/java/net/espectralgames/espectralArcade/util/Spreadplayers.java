package net.espectralgames.espectralArcade.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Java port of the datapack {@code spreadplayers <x> <z> <minDistance> <maxDistance> <respectTeams>}.
 *
 * <p>Each player attempts up to 1000 random positions within
 * {@code (centerX ± maxDistance, centerZ ± maxDistance)}; candidates within
 * {@code minDistance} of an already-placed player in the same bucket are rejected.
 * When {@code respectTeams} is {@code true}, players are grouped by their main
 * scoreboard team and spread independently within each bucket. The final y is
 * the world highest block + 1 (matching the datapack {@code spreadplayers}
 * semantics of placing the entity on the surface).
 */
public final class Spreadplayers {

    private static final int MAX_ATTEMPTS = 1000;

    private Spreadplayers() {}

    public static void spread(World world,
                              Collection<? extends Player> players,
                              double centerX, double centerZ,
                              double minDistance, double maxDistance,
                              boolean respectTeams) {
        if (world == null || players == null || players.isEmpty()) return;

        if (!respectTeams) {
            spreadBucket(world, players, centerX, centerZ, minDistance, maxDistance);
            return;
        }

        // respectTeams: bucket by main scoreboard team (null bucket for teamless players).
        Map<Team, List<Player>> buckets = new HashMap<>();
        for (Player p : players) {
            Team t = Bukkit.getScoreboardManager().getMainScoreboard().getPlayerTeam(p);
            buckets.computeIfAbsent(t, k -> new ArrayList<>()).add(p);
        }
        for (List<Player> bucket : buckets.values()) {
            spreadBucket(world, bucket, centerX, centerZ, minDistance, maxDistance);
        }
    }

    private static void spreadBucket(World world, Collection<? extends Player> bucket,
                                      double centerX, double centerZ,
                                      double minDistance, double maxDistance) {
        // Avoid double-spending ThreadLocalRandom by drawing one per candidate.
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        // List of (x, z) of placed players in this bucket, used for minDistance rejection.
        List<double[]> placed = new ArrayList<>(bucket.size());
        double minDistSq = minDistance * minDistance;

        for (Player p : bucket) {
            if (p == null) continue;
            double[] pick = null;
            for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
                double x = centerX + rng.nextDouble(-maxDistance, maxDistance);
                double z = centerZ + rng.nextDouble(-maxDistance, maxDistance);
                if (tooClose(placed, x, z, minDistSq)) continue;
                pick = new double[]{x, z};
                break;
            }
            // If nothing passed after 1000 attempts, fall back to the centre point.
            if (pick == null) pick = new double[]{centerX, centerZ};
            placed.add(pick);

            int y = world.getHighestBlockYAt((int) Math.floor(pick[0]), (int) Math.floor(pick[1])) + 1;
            p.teleportAsync(new Location(world, pick[0] + 0.5, y + 1, pick[1] + 0.5));
        }
    }

    private static boolean tooClose(List<double[]> placed, double x, double z, double minDistSq) {
        for (double[] pt : placed) {
            double dx = pt[0] - x;
            double dz = pt[1] - z;
            if (dx * dx + dz * dz < minDistSq) return true;
        }
        return false;
    }
}
