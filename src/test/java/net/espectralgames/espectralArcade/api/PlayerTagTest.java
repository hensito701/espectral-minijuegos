package net.espectralgames.espectralArcade.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link PlayerTag}.
 * <p>
 * These verify (a) the enum has exactly 17 constants — the canonical roster
 * of datapack scoreboard tags we mirror in Java — and (b) each constant's
 * {@link PlayerTag#tag()} string matches the datapack tag exactly.
 */
class PlayerTagTest {

    @Test
    void enumHasExactlySeventeenConstants() {
        assertEquals(17, PlayerTag.values().length);
    }

    @Test
    void anvilStormTagIsAnvilStorm() {
        assertEquals("anvilstorm", PlayerTag.ANVILSTORM.tag());
    }

    @Test
    void spleefTagIsSpleef() {
        assertEquals("spleef", PlayerTag.SPLEEF.tag());
    }

    @Test
    void sumoTagIsSumo() {
        assertEquals("sumo", PlayerTag.SUMO.tag());
    }

    @Test
    void tntRunTagIsTntRun() {
        assertEquals("tntrun", PlayerTag.TNTRUN.tag());
    }

    @Test
    void chhuntTagIsChhunt() {
        assertEquals("chhunt", PlayerTag.CHHUNT.tag());
    }

    @Test
    void chChickenTagIsChChicken() {
        assertEquals("ch_chicken", PlayerTag.CH_CHICKEN.tag());
    }

    @Test
    void chHunterTagIsChHunter() {
        assertEquals("ch_hunter", PlayerTag.CH_HUNTER.tag());
    }

    @Test
    void chDisplayHunterTagIsChDisplayHunter() {
        assertEquals("ch_display_hunter", PlayerTag.CH_DISPLAY_HUNTER.tag());
    }

    @Test
    void efifaTagIsEfifa() {
        assertEquals("efifa", PlayerTag.EFIFA.tag());
    }

    @Test
    void efRedTagIsEfRed() {
        assertEquals("ef_red", PlayerTag.EF_RED.tag());
    }

    @Test
    void efBlueTagIsEfBlue() {
        assertEquals("ef_blue", PlayerTag.EF_BLUE.tag());
    }

    @Test
    void efWaitingTagIsEfWaiting() {
        assertEquals("ef_waiting", PlayerTag.EF_WAITING.tag());
    }

    @Test
    void efGoalTagIsEfGoal() {
        assertEquals("ef_goal", PlayerTag.EF_GOAL.tag());
    }

    @Test
    void efAssistTagIsEfAssist() {
        assertEquals("ef_assist", PlayerTag.EF_ASSIST.tag());
    }

    @Test
    void efDisplayRedTagIsEfDisplayRed() {
        assertEquals("ef_display_red", PlayerTag.EF_DISPLAY_RED.tag());
    }

    @Test
    void efDisplayBlueTagIsEfDisplayBlue() {
        assertEquals("ef_display_blue", PlayerTag.EF_DISPLAY_BLUE.tag());
    }

    @Test
    void adminTagIsAdmin() {
        assertEquals("admin", PlayerTag.ADMIN.tag());
    }

    @Test
    void fromTagResolvesAnvilStorm() {
        assertEquals(PlayerTag.ANVILSTORM, PlayerTag.fromTag("anvilstorm"));
    }

    @Test
    void fromTagReturnsNullOnUnknown() {
        assertNull(PlayerTag.fromTag("nope"));
    }

    @Test
    void fromTagRoundTripsAllConstants() {
        for (PlayerTag tag : PlayerTag.values()) {
            assertEquals(tag, PlayerTag.fromTag(tag.tag()),
                    "Round-trip failed for " + tag);
        }
    }
}