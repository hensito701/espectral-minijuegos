package net.espectralgames.espectralArcade.manager;

import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import org.bukkit.Bukkit;
import org.bukkit.boss.KeyedBossBar;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Per-game runtime state, replacing the datapack's per-namespace fake-player scores
 * ({@code game_on}, {@code cd_on}, {@code cd_timer}, {@code clock}, {@code clock_on},
 * {@code game_id}, {@code total_players}, {@code floor1_players}, {@code score_red},
 * {@code score_blue}, {@code ga_code}, {@code even_or_odd}, …).
 *
 * <p>Game-specific transitions land in round 2; round 1 wires the storage shape and
 * the per-tick / per-second schedulers in {@link ArcadeManager}.
 */
public final class GameSession {

    public final ArcadeGame game;
    public int gameId = -1;
    public boolean gameOn = false;
    public boolean cdOn = false;
    public int cdTimer = -1;
    public int clock = 0;
    public boolean clockOn = false;
    public int totalPlayers = 0;

    public final Map<UUID, ArcadePlayer> players = new HashMap<>();

    // chhunt-specific
    public final Set<UUID> chickens = new HashSet<>();
    public final Set<UUID> hunters = new HashSet<>();

    // efifa-specific
    public int scoreRed = 0;
    public int scoreBlue = 0;
    public final Set<UUID> waiting = new HashSet<>();
    public int gaCode = 0;
    public int evenOrOdd = 0;

    // spleef/tntrun floor player counters
    public int floor1Players = 0;
    public int floor2Players = 0;
    public final Map<UUID, Integer> tntrunFuseTimes = new HashMap<>();

    public final List<BukkitTask> scheduledTasks = new ArrayList<>();
    public KeyedBossBar bossbar;

    public GameSession(ArcadeGame game) {
        this.game = game;
    }

    /**
     * Zero all per-round state. Does NOT clear:
     * <ul>
     *     <li>{@link #gameId} (sticky across rounds for salvage semantics)</li>
     *     <li>{@link #game} (immutable for the session's lifetime)</li>
     *     <li>{@link #players} (caller decides whether to flush roster)</li>
     *     <li>{@link #scheduledTasks} (managed by {@link #cancelTasks()})</li>
     *     <li>{@link #bossbar} (managed by ArcadeManager)</li>
     * </ul>
     */
    public void reset() {
        gameOn = false;
        cdOn = false;
        cdTimer = -1;
        clock = 0;
        clockOn = false;
        totalPlayers = 0;
        chickens.clear();
        hunters.clear();
        scoreRed = 0;
        scoreBlue = 0;
        waiting.clear();
        gaCode = 0;
        evenOrOdd = 0;
        floor1Players = 0;
        floor2Players = 0;
    }

    public void cancelTasks() {
        for (BukkitTask t : scheduledTasks) {
            if (t != null) t.cancel();
        }
        scheduledTasks.clear();
    }

    public int getPlayerCount() {
        return players.size();
    }

    public boolean isActive() {
        return gameOn || cdOn;
    }

    public void addScheduled(BukkitTask t) {
        if (t != null) scheduledTasks.add(t);
    }

    /**
     * Convenience for tests / round-2 code: cancel every scheduled task and
     * remove the bossbar from every online player.
     */
    public void teardown() {
        cancelTasks();
        if (bossbar != null) {
            Bukkit.getOnlinePlayers().forEach(bossbar::removePlayer);
        }
    }
    // Java-bean accessors (for tests and external callers)
    public int getGameId() { return gameId; }
    public void setGameId(int gameId) { this.gameId = gameId; }
    public boolean isGameOn() { return gameOn; }
    public void setGameOn(boolean gameOn) { this.gameOn = gameOn; }
    public boolean isCdOn() { return cdOn; }
    public void setCdOn(boolean cdOn) { this.cdOn = cdOn; }
    public int getCdTimer() { return cdTimer; }
    public void setCdTimer(int cdTimer) { this.cdTimer = cdTimer; }
    public int getClock() { return clock; }
    public void setClock(int clock) { this.clock = clock; }
    public boolean isClockOn() { return clockOn; }
    public void setClockOn(boolean clockOn) { this.clockOn = clockOn; }
    public int getTotalPlayers() { return totalPlayers; }
    public void setTotalPlayers(int totalPlayers) { this.totalPlayers = totalPlayers; }
    public int getScoreRed() { return scoreRed; }
    public void setScoreRed(int scoreRed) { this.scoreRed = scoreRed; }
    public int getScoreBlue() { return scoreBlue; }
    public void setScoreBlue(int scoreBlue) { this.scoreBlue = scoreBlue; }
    public List<BukkitTask> getScheduledTasks() { return scheduledTasks; }
    public KeyedBossBar getBossbar() { return bossbar; }
    public void setBossbar(KeyedBossBar b) { this.bossbar = b; }
    public java.util.Map<UUID, ArcadePlayer> getPlayers() { return players; }
    public ArcadeGame getGame() { return game; }
}
