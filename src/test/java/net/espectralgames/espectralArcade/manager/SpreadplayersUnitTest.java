package net.espectralgames.espectralArcade.manager;

import net.espectralgames.espectralArcade.util.SpreadplayersMath;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the spreadplayers placement predicate
 * {@link SpreadplayersMath#isValidCandidate}.
 * <p>
 * Mirrors the datapack {@code spreadplayers <x> <z> <minDistance> <maxDistance>}
 * semantics: candidate must lie inside (cx +/- maxDist, cz +/- maxDist) and
 * must be at least minDistance from every already-placed point.
 */
class SpreadplayersUnitTest {

    private static final double CX = 0.0;
    private static final double CZ = 0.0;

    @Test
    void emptyPlacedListAcceptsAnyCandidateInsideRadius() {
        List<double[]> placed = new ArrayList<>();
        assertTrue(SpreadplayersMath.isValidCandidate(
                5.0, 5.0, placed, 2.0, 50.0, CX, CZ));
    }

    @Test
    void singleAnchorAtOriginRejectsTooCloseCandidate() {
        List<double[]> placed = new ArrayList<>();
        placed.add(new double[]{0.0, 0.0});

        // distance = 1.5 < minDistance 2 → must be rejected
        assertFalse(SpreadplayersMath.isValidCandidate(
                1.5, 0.0, placed, 2.0, 50.0, CX, CZ));
    }

    @Test
    void singleAnchorAtOriginAcceptsFarEnoughCandidate() {
        List<double[]> placed = new ArrayList<>();
        placed.add(new double[]{0.0, 0.0});

        // distance = 2.5 >= minDistance 2 → accepted
        assertTrue(SpreadplayersMath.isValidCandidate(
                2.5, 0.0, placed, 2.0, 50.0, CX, CZ));
    }

    @Test
    void singleAnchorRejectsCandidateJustBelowMinDistance() {
        List<double[]> placed = new ArrayList<>();
        placed.add(new double[]{0.0, 0.0});

        // distance just under minDist → rejected
        assertFalse(SpreadplayersMath.isValidCandidate(
                1.999, 0.0, placed, 2.0, 50.0, CX, CZ));
    }

    @Test
    void candidateOutsideMaxRadiusIsRejected() {
        List<double[]> placed = new ArrayList<>();
        // 51 > maxDist 50 → out of the search box
        assertFalse(SpreadplayersMath.isValidCandidate(
                51.0, 0.0, placed, 2.0, 50.0, CX, CZ));
    }

    @Test
    void candidateOnMaxRadiusEdgeIsAccepted() {
        List<double[]> placed = new ArrayList<>();
        // exactly at the edge of the box is still inside
        assertTrue(SpreadplayersMath.isValidCandidate(
                50.0, 0.0, placed, 2.0, 50.0, CX, CZ));
    }

    @Test
    void multipleAnchorsEnforcePairwiseDistance() {
        List<double[]> placed = new ArrayList<>();
        placed.add(new double[]{0.0, 0.0});
        placed.add(new double[]{10.0, 0.0});

        // too close to first (dist 1)
        assertFalse(SpreadplayersMath.isValidCandidate(
                1.0, 0.0, placed, 5.0, 50.0, CX, CZ));

        // too close to second (dist 1)
        assertFalse(SpreadplayersMath.isValidCandidate(
                11.0, 0.0, placed, 5.0, 50.0, CX, CZ));

        // far from both (dist sqrt(50) ≈ 7.07 from origin and (10,0))
        assertTrue(SpreadplayersMath.isValidCandidate(
                5.0, 5.0, placed, 5.0, 50.0, CX, CZ));
    }

    @Test
    void nullPlacedListTreatedAsEmpty() {
        assertTrue(SpreadplayersMath.isValidCandidate(
                3.0, 4.0, null, 2.0, 50.0, CX, CZ));
    }

    @Test
    void stressTestAlgorithmRespectsMinAndMaxDistance() {
        final int n = 100;
        final double maxDist = 50.0;
        final double minDist = 5.0;
        final int repeats = 50;

        for (int rep = 0; rep < repeats; rep++) {
            List<double[]> placed = new ArrayList<>(n);
            ThreadLocalRandom rng = ThreadLocalRandom.current();

            for (int i = 0; i < n; i++) {
                double[] chosen = null;
                for (int attempt = 0; attempt < 1000; attempt++) {
                    double x = CX + rng.nextDouble(-maxDist, maxDist);
                    double z = CZ + rng.nextDouble(-maxDist, maxDist);
                    if (SpreadplayersMath.isValidCandidate(
                            x, z, placed, minDist, maxDist, CX, CZ)) {
                        chosen = new double[]{x, z};
                        break;
                    }
                }
                assertNotNull(chosen,
                        "spreadplayers failed to place player " + i
                                + " after 1000 attempts in rep " + rep);
                placed.add(chosen);
            }

            // Verify all constraints across the resulting placement.
            for (int i = 0; i < placed.size(); i++) {
                double[] pi = placed.get(i);
                assertTrue(Math.abs(pi[0] - CX) <= maxDist + 1e-9);
                assertTrue(Math.abs(pi[1] - CZ) <= maxDist + 1e-9);
                for (int j = i + 1; j < placed.size(); j++) {
                    double[] pj = placed.get(j);
                    double dx = pi[0] - pj[0];
                    double dz = pi[1] - pj[1];
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    assertTrue(dist >= minDist - 1e-9,
                            "pairwise distance violated: " + dist
                                    + " < " + minDist
                                    + " (i=" + i + ", j=" + j + ", rep=" + rep + ")");
                }
            }
        }
    }
}