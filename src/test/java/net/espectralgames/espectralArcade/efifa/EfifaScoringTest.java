package net.espectralgames.espectralArcade.efifa;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link EfifaScoring#computeGaCode}.
 *
 * <p>Covers the full 16-cell truth table for the (scorerTeam, prevTeam,
 * goalTeam, hasPrev) input — the ga_code returned is one of {1, 2, 3, 4}.
 *
 * <p>Team ids: 0 = red, 1 = blue, -1 = unknown. {@code goalTeam} is the
 * team that conceded the goal (so {@code 0} means red's net was breached).
 *
 * <p>Truth table (read top to bottom):
 * <pre>
 *   scorer  prev   goal  hasPrev  → ga_code  meaning
 *   ------  -----  ----  -------  -- -------- ---------------------------------
 *     -1    -1     0/1   false       2       unassisted goal (unknown scorer)
 *     -1    -1     0/1   true        1       unknown hitter, prev exists → treat as own goal
 *      0    -1     0     false       1       red own-goal (no prev)
 *      0    -1     1     false       2       red scores into blue (no prev)
 *      1    -1     0     false       2       blue scores into red (no prev)
 *      1    -1     1     false       1       blue own-goal (no prev)
 *      0     0     0     true        3       red own-goal, red prev (double-pass)
 *      0     1     0     true        4       red own-goal, blue prev (swap)
 *      1     0     1     true        3       blue own-goal, blue prev (double-pass)
 *      1     1     1     true        4       blue own-goal, red prev (swap)
 *      0     0     1     true        2       red scores into blue, red prev (assist)
 *      0     1     1     true        1       red scores into blue, blue prev (own-goal-recovery)
 *      1     0     0     true        1       blue scores into red, red prev (own-goal-recovery)
 *      1     1     0     true        2       blue scores into red, blue prev (assist)
 * </pre>
 */
class EfifaScoringTest {

    // ----- ga=1: own goal -----
    @Test
    void ownGoalRedPlayerNoPrev() {
        // Red scorer, red conceded, no prev hitter → own goal.
        assertEquals(1, EfifaScoring.computeGaCode(0, -1, 0, false));
    }

    @Test
    void ownGoalBluePlayerNoPrev() {
        assertEquals(1, EfifaScoring.computeGaCode(1, -1, 1, false));
    }

    @Test
    void ownGoalRecovery_redScored_bluePrev() {
        // Red scores into blue's net, but the last hitter was blue (rare)
        assertEquals(1, EfifaScoring.computeGaCode(0, 1, 1, true));
    }

    @Test
    void ownGoalRecovery_blueScored_redPrev() {
        assertEquals(1, EfifaScoring.computeGaCode(1, 0, 0, true));
    }

    @Test
    void ownGoal_unknownScorer() {
        // Unknown scorer, with prev hitter → conservative own goal
        assertEquals(1, EfifaScoring.computeGaCode(-1, 0, 0, true));
    }

    // ----- ga=2: goal + assist -----
    @Test
    void unassistedGoal_redNoPrev() {
        // Red scores into blue (red scored, blue conceded)
        assertEquals(2, EfifaScoring.computeGaCode(0, -1, 1, false));
    }

    @Test
    void unassistedGoal_blueNoPrev() {
        // Blue scores into red
        assertEquals(2, EfifaScoring.computeGaCode(1, -1, 0, false));
    }

    @Test
    void unassistedGoal_unknownScorer() {
        // Unknown scorer, no prev → conservative normal goal
        assertEquals(2, EfifaScoring.computeGaCode(-1, -1, 0, false));
    }

    @Test
    void goalAndAssist_redScores_redPrev() {
        assertEquals(2, EfifaScoring.computeGaCode(0, 0, 1, true));
    }

    @Test
    void goalAndAssist_blueScores_bluePrev() {
        assertEquals(2, EfifaScoring.computeGaCode(1, 1, 0, true));
    }

    // ----- ga=3: double-pass -----
    @Test
    void doublePass_redOwnGoal_redPrev() {
        // Red scored into red's own net, prev hitter is also red
        assertEquals(3, EfifaScoring.computeGaCode(0, 0, 0, true));
    }

    @Test
    void doublePass_blueOwnGoal_bluePrev() {
        assertEquals(3, EfifaScoring.computeGaCode(1, 1, 1, true));
    }

    // ----- ga=4: swap -----
    @Test
    void swap_redOwnGoal_bluePrev() {
        // Red scored into red's own net, prev hitter is blue
        assertEquals(4, EfifaScoring.computeGaCode(0, 1, 0, true));
    }

    @Test
    void swap_blueOwnGoal_redPrev() {
        assertEquals(4, EfifaScoring.computeGaCode(1, 0, 1, true));
    }

    // ----- invariant: result is always in 1..4 -----
    @Test
    void allInputsReturnInRange() {
        for (int scorer = -1; scorer <= 1; scorer++) {
            for (int prev = -1; prev <= 1; prev++) {
                for (int goal = 0; goal <= 1; goal++) {
                    for (int hasPrevInt = 0; hasPrevInt <= 1; hasPrevInt++) {
                        boolean hasPrev = hasPrevInt == 1;
                        int code = EfifaScoring.computeGaCode(scorer, prev, goal, hasPrev);
                        assertTrue(code >= 1 && code <= 4,
                                "scorer=" + scorer + " prev=" + prev
                                        + " goal=" + goal + " hasPrev=" + hasPrev
                                        + " → " + code);
                    }
                }
            }
        }
    }
}
