package net.espectralgames.espectralArcade.efifa;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link EfifaBall#isAtGoal(Entity, Location, double)}.
 *
 * <p>Checks the goal-line predicate used by the eFIFA goal detector. The
 * ball is "at a goal" when its X and Z coordinates are within
 * {@code tolerance} of the goal's X and Z (Y is intentionally ignored —
 * the ball can be in the air when it crosses the line).
 */
class EfifaBallTest {

    private static final double TOL = 1.5d;

    @Test
    void ballExactlyAtGoalIsAtGoal() {
        World w = mock(World.class);
        Location goal = new Location(w, 34.7, 99, 71);
        Entity ball = mockBall(w, 34.7, 99, 71);
        assertTrue(EfifaBall.isAtGoal(ball, goal, TOL));
    }

    @Test
    void ballWithinToleranceIsAtGoal() {
        World w = mock(World.class);
        Location goal = new Location(w, 34.7, 99, 71);
        Entity ball = mockBall(w, 35.5, 100, 71.8);
        assertTrue(EfifaBall.isAtGoal(ball, goal, TOL));
    }

    @Test
    void ballJustOutsideToleranceIsNotAtGoal() {
        World w = mock(World.class);
        Location goal = new Location(w, 34.7, 99, 71);
        Entity ball = mockBall(w, 36.5, 99, 71);
        assertFalse(EfifaBall.isAtGoal(ball, goal, TOL));
    }

    @Test
    void ballFarFromGoalIsNotAtGoal() {
        World w = mock(World.class);
        Location goal = new Location(w, 34.7, 99, 71);
        Entity ball = mockBall(w, 0, 100, 75);
        assertFalse(EfifaBall.isAtGoal(ball, goal, TOL));
    }

    @Test
    void yCoordinateIsIgnored() {
        // The ball can be in the air when it crosses the line — only X/Z
        // should be checked.
        World w = mock(World.class);
        Location goal = new Location(w, 34.7, 99, 71);
        Entity ball = mockBall(w, 34.7, 250, 71);
        assertTrue(EfifaBall.isAtGoal(ball, goal, TOL));
    }

    @Test
    void nullBallReturnsFalse() {
        World w = mock(World.class);
        Location goal = new Location(w, 34.7, 99, 71);
        assertFalse(EfifaBall.isAtGoal(null, goal, TOL));
    }

    @Test
    void nullGoalReturnsFalse() {
        World w = mock(World.class);
        Entity ball = mockBall(w, 0, 100, 75);
        assertFalse(EfifaBall.isAtGoal(ball, null, TOL));
    }

    @Test
    void toleranceEdge_inclusive() {
        World w = mock(World.class);
        Location goal = new Location(w, 0, 99, 0);
        // Exactly tolerance away on X — should be considered "at goal" (inclusive)
        Entity ball = mockBall(w, 1.5d, 99, 0);
        assertTrue(EfifaBall.isAtGoal(ball, goal, TOL));
    }

    @Test
    void differentGoals_compareToRed() {
        // Verify the predicate is symmetric: it should work for both red and blue goal coords.
        World w = mock(World.class);
        Location redGoal  = new Location(w, -35.7, 99, 71);
        Location blueGoal = new Location(w,  34.7, 99, 71);
        Entity redBall  = mockBall(w, -35.7, 99, 71);
        Entity blueBall = mockBall(w,  34.7, 99, 71);
        assertTrue(EfifaBall.isAtGoal(redBall,  redGoal,  TOL));
        assertTrue(EfifaBall.isAtGoal(blueBall, blueGoal, TOL));
        assertFalse(EfifaBall.isAtGoal(redBall, blueGoal, TOL));
        assertFalse(EfifaBall.isAtGoal(blueBall, redGoal,  TOL));
    }

    /**
     * Mockito does not stub {@link Entity#getLocation()} by default; we
     * reflect the X/Y/Z into the mock's {@code location} via a sub-class
     * that returns a real Location.
     */
    private static Entity mockBall(World w, double x, double y, double z) {
        Entity e = mock(Entity.class);
        when(e.getLocation()).thenReturn(new Location(w, x, y, z));
        when(e.getWorld()).thenReturn(w);
        return e;
    }
}
