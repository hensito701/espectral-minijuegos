package net.espectralgames.espectralArcade.manager;

import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link GameSession}.
 * <p>
 * Pins the lifecycle invariants: starts inactive with cdTimer = -1;
 * {@link GameSession#isActive()} turns true when either the game is on or
 * the countdown is on; {@link GameSession#reset()} clears per-game counters
 * and tasks; the player map is observable via {@link GameSession#getPlayerCount()}.
 */
class GameSessionTest {

    @Test
    void gameIdStartsAtMinusOne() {
        GameSession s = new GameSession(ArcadeGame.ANVILSTORM);
        assertEquals(-1, s.getGameId());
    }

    @Test
    void isActiveFalseInitially() {
        GameSession s = new GameSession(ArcadeGame.ANVILSTORM);
        assertFalse(s.isActive());
    }

    @Test
    void setGameOnActivatesSession() {
        GameSession s = new GameSession(ArcadeGame.ANVILSTORM);
        s.setGameOn(true);
        assertTrue(s.isActive());
    }

    @Test
    void setCdOnActivatesSession() {
        GameSession s = new GameSession(ArcadeGame.ANVILSTORM);
        s.setCdOn(true);
        assertTrue(s.isActive());
    }

    @Test
    void resetClearsCountdownFlags() {
        GameSession s = new GameSession(ArcadeGame.ANVILSTORM);
        s.setGameOn(true);
        s.setCdOn(true);
        s.setClock(123);

        s.reset();

        assertFalse(s.isCdOn());
        assertFalse(s.isClockOn());
        assertEquals(-1, s.getCdTimer());
        assertEquals(0, s.getClock());
    }

    @Test
    void resetClearsScores() {
        GameSession s = new GameSession(ArcadeGame.EFIFA);
        s.setScoreRed(3);
        s.setScoreBlue(2);

        s.reset();

        assertEquals(0, s.getScoreRed());
        assertEquals(0, s.getScoreBlue());
    }

    @Test
    void addScheduledIncrementsTaskList() {
        GameSession s = new GameSession(ArcadeGame.ANVILSTORM);
        assertEquals(0, s.getScheduledTasks().size());

        BukkitTask task = mock(BukkitTask.class);
        s.addScheduled(task);

        assertEquals(1, s.getScheduledTasks().size());
    }

    @Test
    void cancelTasksEmptiesTaskList() {
        GameSession s = new GameSession(ArcadeGame.ANVILSTORM);
        s.addScheduled(mock(BukkitTask.class));
        s.addScheduled(mock(BukkitTask.class));
        assertEquals(2, s.getScheduledTasks().size());

        s.cancelTasks();

        assertEquals(0, s.getScheduledTasks().size());
    }

    @Test
    void getPlayerCountReturnsZeroInitially() {
        GameSession s = new GameSession(ArcadeGame.ANVILSTORM);
        assertEquals(0, s.getPlayerCount());
    }

    @Test
    void getPlayerCountReflectsInsertedPlayer() {
        GameSession s = new GameSession(ArcadeGame.ANVILSTORM);
        UUID id = UUID.randomUUID();
        ArcadePlayer player = mock(ArcadePlayer.class);
        s.getPlayers().put(id, player);

        assertEquals(1, s.getPlayerCount());
    }

    @Test
    void getGameReturnsConstructorArgument() {
        GameSession s = new GameSession(ArcadeGame.SPLEEF);
        assertEquals(ArcadeGame.SPLEEF, s.getGame());
    }

    @Test
    void setClockUpdatesClock() {
        GameSession s = new GameSession(ArcadeGame.SUMO);
        s.setClock(42);
        assertEquals(42, s.getClock());
    }

    @Test
    void setCdTimerUpdatesValue() {
        GameSession s = new GameSession(ArcadeGame.ANVILSTORM);
        s.setCdTimer(400);
        assertEquals(400, s.getCdTimer());
    }

    @Test
    void setClockOnActivatesCountdown() {
        GameSession s = new GameSession(ArcadeGame.SPLEEF);
        s.setClockOn(true);
        assertTrue(s.isClockOn());
    }

    @Test
    void newSessionIsNotCountingDown() {
        GameSession s = new GameSession(ArcadeGame.TNTRUN);
        assertFalse(s.isClockOn());
        assertFalse(s.isCdOn());
    }

    @SuppressWarnings("unused")
    private static void touchBukkitImport() {
        // Bukkit reference keeps the import live for IDE refactors even if a
        // future test doesn't reference it directly.
        Object ignored = Bukkit.getServer();
    }
}