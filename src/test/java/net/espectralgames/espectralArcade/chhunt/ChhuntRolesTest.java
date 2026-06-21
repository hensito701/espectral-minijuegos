package net.espectralgames.espectralArcade.chhunt;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pure-function tests for {@link ChhuntRoles#chickenCountForTotalPlayers(int)}.
 *
 * <p>The mapping is taken 1:1 from {@code chhunt:mechanics/choose_victims}:
 * <pre>
 *   1..6   players -> 1 chicken
 *   7..10  players -> 2 chickens
 *   11..14 players -> 3 chickens
 *   15..16 players -> 4 chickens
 * </pre>
 *
 * <p>Out-of-range inputs are clamped to the [1, 16] band so callers can pass
 * an arbitrary player count without crashing the test.
 */
class ChhuntRolesTest {

    @ParameterizedTest(name = "{0} players -> {1} chicken(s)")
    @CsvSource({
            // 1..6 -> 1
            "1, 1", "2, 1", "3, 1", "4, 1", "5, 1", "6, 1",
            // 7..10 -> 2
            "7, 2", "8, 2", "9, 2", "10, 2",
            // 11..14 -> 3
            "11, 3", "12, 3", "13, 3", "14, 3",
            // 15..16 -> 4
            "15, 4", "16, 4"
    })
    void chickenCountFollowsDatapackTable(int players, int expectedChickens) {
        assertEquals(expectedChickens, ChhuntRoles.chickenCountForTotalPlayers(players));
    }

    @Test
    @DisplayName("zero players clamps to 1 (matches min bucket)")
    void zeroClampsToOne() {
        assertEquals(1, ChhuntRoles.chickenCountForTotalPlayers(0));
    }

    @Test
    @DisplayName("negative players clamps to 1 (matches min bucket)")
    void negativeClampsToOne() {
        assertEquals(1, ChhuntRoles.chickenCountForTotalPlayers(-7));
    }

    @Test
    @DisplayName("above-max players clamps to 4 (max bucket)")
    void aboveMaxClampsToFour() {
        assertEquals(4, ChhuntRoles.chickenCountForTotalPlayers(99));
        assertEquals(4, ChhuntRoles.chickenCountForTotalPlayers(17));
    }

    @Test
    @DisplayName("boundaries: 6→1, 7→2, 10→2, 11→3, 14→3, 15→4, 16→4")
    void boundariesBehaveAsExpected() {
        assertEquals(1, ChhuntRoles.chickenCountForTotalPlayers(6));
        assertEquals(2, ChhuntRoles.chickenCountForTotalPlayers(7));
        assertEquals(2, ChhuntRoles.chickenCountForTotalPlayers(10));
        assertEquals(3, ChhuntRoles.chickenCountForTotalPlayers(11));
        assertEquals(3, ChhuntRoles.chickenCountForTotalPlayers(14));
        assertEquals(4, ChhuntRoles.chickenCountForTotalPlayers(15));
        assertEquals(4, ChhuntRoles.chickenCountForTotalPlayers(16));
    }
}
