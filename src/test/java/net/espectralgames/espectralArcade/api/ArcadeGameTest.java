package net.espectralgames.espectralArcade.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ArcadeGame}.
 * <p>
 * These pin the public constants of every minigame: min/max player counts,
 * the datapack namespace string, and the {@link ArcadeGame#countsUp()} helper.
 * The numbers are intentionally hard-coded from
 * {@code docs/PLAN_v1.0.0.md} and the datapack
 * {@code Espectral_Arcade_v1.6.0} so any drift is caught at test time.
 */
class ArcadeGameTest {

    @Test
    void lobbyHasZeroMinPlayers() {
        assertEquals(0, ArcadeGame.LOBBY.getMinPlayers());
    }

    @Test
    void anvilStormMinPlayersIsTwo() {
        assertEquals(2, ArcadeGame.ANVILSTORM.getMinPlayers());
    }

    @Test
    void spleefMinPlayersIsTwo() {
        assertEquals(2, ArcadeGame.SPLEEF.getMinPlayers());
    }

    @Test
    void sumoMinPlayersIsTwo() {
        assertEquals(2, ArcadeGame.SUMO.getMinPlayers());
    }

    @Test
    void tntRunMinPlayersIsTwo() {
        assertEquals(2, ArcadeGame.TNTRUN.getMinPlayers());
    }

    @Test
    void chhuntMinPlayersIsThree() {
        assertEquals(3, ArcadeGame.CHHUNT.getMinPlayers());
    }

    @Test
    void efifaMinPlayersIsSix() {
        assertEquals(6, ArcadeGame.EFIFA.getMinPlayers());
    }

    @Test
    void lobbyHasUnboundedMaxPlayers() {
        assertEquals(Integer.MAX_VALUE, ArcadeGame.LOBBY.getMaxPlayers());
    }

    @Test
    void anvilStormHasUnboundedMaxPlayers() {
        assertEquals(Integer.MAX_VALUE, ArcadeGame.ANVILSTORM.getMaxPlayers());
    }

    @Test
    void spleefHasUnboundedMaxPlayers() {
        assertEquals(Integer.MAX_VALUE, ArcadeGame.SPLEEF.getMaxPlayers());
    }

    @Test
    void sumoHasUnboundedMaxPlayers() {
        assertEquals(Integer.MAX_VALUE, ArcadeGame.SUMO.getMaxPlayers());
    }

    @Test
    void tntRunHasUnboundedMaxPlayers() {
        assertEquals(Integer.MAX_VALUE, ArcadeGame.TNTRUN.getMaxPlayers());
    }

    @Test
    void chhuntMaxPlayersIsSixteen() {
        assertEquals(16, ArcadeGame.CHHUNT.getMaxPlayers());
    }

    @Test
    void efifaMaxPlayersIsFifty() {
        assertEquals(50, ArcadeGame.EFIFA.getMaxPlayers());
    }

    @Test
    void lobbyNamespaceIsLobby() {
        assertEquals("lobby", ArcadeGame.LOBBY.getNamespace());
    }

    @Test
    void anvilStormNamespaceIsAnvilStorm() {
        assertEquals("anvilstorm", ArcadeGame.ANVILSTORM.getNamespace());
    }

    @Test
    void spleefNamespaceIsSpleef() {
        assertEquals("spleef", ArcadeGame.SPLEEF.getNamespace());
    }

    @Test
    void sumoNamespaceIsSumo() {
        assertEquals("sumo", ArcadeGame.SUMO.getNamespace());
    }

    @Test
    void tntRunNamespaceIsTntRun() {
        assertEquals("tntrun", ArcadeGame.TNTRUN.getNamespace());
    }

    @Test
    void chhuntNamespaceIsChhunt() {
        assertEquals("chhunt", ArcadeGame.CHHUNT.getNamespace());
    }

    @Test
    void efifaNamespaceIsEfifa() {
        assertEquals("efifa", ArcadeGame.EFIFA.getNamespace());
    }

    @Test
    void countsUpIsTrueForAnvilStorm() {
        assertTrue(ArcadeGame.ANVILSTORM.countsUp());
    }

    @Test
    void countsUpIsTrueForSpleef() {
        assertTrue(ArcadeGame.SPLEEF.countsUp());
    }

    @Test
    void countsUpIsTrueForSumo() {
        assertTrue(ArcadeGame.SUMO.countsUp());
    }

    @Test
    void countsUpIsTrueForTntRun() {
        assertTrue(ArcadeGame.TNTRUN.countsUp());
    }

    @Test
    void countsUpIsFalseForLobby() {
        assertFalse(ArcadeGame.LOBBY.countsUp());
    }

    @Test
    void countsUpIsFalseForChhunt() {
        assertFalse(ArcadeGame.CHHUNT.countsUp());
    }

    @Test
    void countsUpIsFalseForEfifa() {
        assertFalse(ArcadeGame.EFIFA.countsUp());
    }

    @Test
    void fromNamespaceReturnsAnvilStorm() {
        assertEquals(ArcadeGame.ANVILSTORM, ArcadeGame.fromNamespace("anvilstorm"));
    }

    @Test
    void fromNamespaceReturnsNullOnUnknownNamespace() {
        assertNull(ArcadeGame.fromNamespace("nope"));
    }

    @Test
    void fromNamespaceRoundTripsAllGames() {
        for (ArcadeGame game : ArcadeGame.values()) {
            assertEquals(game, ArcadeGame.fromNamespace(game.getNamespace()),
                    "Round-trip failed for " + game);
        }
    }
}