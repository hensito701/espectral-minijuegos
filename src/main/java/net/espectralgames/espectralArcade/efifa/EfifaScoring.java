package net.espectralgames.espectralArcade.efifa;

import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.espectralgames.espectralArcade.util.SoundUtils;
import net.espectralgames.espectralArcade.util.TeamUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Armadillo;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Goal &amp; assist attribution for eFIFA.
 *
 * <p>The datapack tracks {@code last_hit} (UUID of last hitter) and a
 * {@code ga_code} (1..4) which classifies the goal:
 * <ul>
 *   <li><b>1</b> — own goal (scorer on opposite team of the goal)</li>
 *   <li><b>2</b> — goal + assist (scorer &amp; prev hitter on the same team)</li>
 *   <li><b>3</b> — double-pass (prev hitter also scored; promote prev to assist)</li>
 *   <li><b>4</b> — swap (rare, recovered case)</li>
 * </ul>
 *
 * <p>Implementation: {@link #computeGaCode} is a pure function; tests cover the
 * full 16-cell truth table.
 */
public final class EfifaScoring {

    public static final String KEY_LAST_HIT = "efifa_last_hit_uuid";
    public static final String KEY_PREV_HIT  = "efifa_prev_hit_uuid";

    /** Scratch map keyed by session identity (no strong reference). */
    private static final Map<GameSession, Map<String, String>> SCRATCH = new WeakHashMap<>();

    private EfifaScoring() {}

    // -----------------------------------------------------------------
    //  Pure function — exposed for unit tests
    // -----------------------------------------------------------------
    /**
     * @param scorerTeam team id of the player credited with the most recent hit
     *                   (0 = red, 1 = blue, -1 = unknown)
     * @param prevTeam   team id of the previous hitter (or -1 if none)
     * @param goalTeam   team id of the team that conceded the goal
     *                   (0 = red conceded, 1 = blue conceded)
     * @param hasPrev    whether a previous hitter exists
     * @return ga_code 1..4 per the legend above
     */
    public static int computeGaCode(int scorerTeam, int prevTeam, int goalTeam, boolean hasPrev) {
        // ga_code truth table:
        //  1 — own goal (scorer on the same team as the goal that was just conceded)
        //  2 — goal + assist (scorer and prev on the same team, the OTHER team conceded)
        //  3 — double-pass (scorer on conceded team AND prev on same team — both "scored")
        //  4 — swap (scorer on conceded team AND prev on the OTHER team)
        if (!hasPrev) {
            if (scorerTeam != -1 && goalTeam != -1 && scorerTeam == goalTeam) return 1;
            return 2;
        }
        if (scorerTeam == -1) return 1;
        if (scorerTeam == goalTeam) {
            // Scorer is on the team that conceded the goal.
            return (prevTeam == scorerTeam) ? 3 : 4;
        }
        // Scorer is on the team that scored.
        return (prevTeam == scorerTeam) ? 2 : 1;
    }

    // -----------------------------------------------------------------
    //  Attribution — runs once per tick when the ball is "just hit"
    // -----------------------------------------------------------------

    /**
     * Promote the most recent {@code last_hit} into {@code prev_hit}, record
     * the new {@code last_hit} and tag the candidate goal scorer / assist
     * player. Called on every {@link EfifaGame#tick}.
     *
     * <p>The datapack detects "just hit" via {@code HurtTime=10s}; we mirror
     * that by reacting to {@link Armadillo#getHurtTime()} crossing the
     * 10-tick threshold since the previous read.
     */
    public static void attributeGoalAndAssist(GameSession session, ArcadeManager mgr) {
        if (session == null || mgr == null || !session.gameOn) return;
        // TODO round 4: re-implement HurtTime-based attribution. Paper 1.21.11
        //   dropped Armadillo#getHurtTime; the new "just hit" signal needs to
        //   come from a higher-level event (ball-take-damage / velocity).
        UUID lastHitter = readHit(session, KEY_LAST_HIT);
        if (lastHitter == null) return;
        ArcadePlayer ap = mgr.player(lastHitter);
        if (ap != null) ap.addTag(PlayerTag.EF_GOAL);
    }

    /**
     * External hook for the engine to record the live hitter. Called from
     * {@code EfifaItemUseListener} when an armadillo is struck by a golden
     * pickaxe. Stamps {@code last_hit} and resets the {@code HurtTime=10s}
     * signal consumption window.
     */
    public static void recordHit(GameSession session, UUID hitter) {
        if (session == null || hitter == null) return;
        UUID prev = readHit(session, KEY_LAST_HIT);
        if (prev != null && !prev.equals(hitter)) {
            writeHit(session, KEY_PREV_HIT, prev);
        } else if (prev == null) {
            writeHit(session, KEY_PREV_HIT, null);
        }
        writeHit(session, KEY_LAST_HIT, hitter);
        session.gaCode = 0; // pending until goal fires
    }

    // -----------------------------------------------------------------
    //  goalRed / goalBlue — fire when the ball enters a goal box
    // -----------------------------------------------------------------

    /**
     * Called when the ball is in the red goal (blue scores).
     */
    public static void goalRed(GameSession session, ArcadeManager mgr) {
        session.scoreBlue++;
        killBall(mgr);
        broadcastGoal(session, mgr, /*blueScored*/ true);
        scheduleKickoff(session, mgr, /*kickoffBlue*/ true);
    }

    /**
     * Called when the ball is in the blue goal (red scores).
     */
    public static void goalBlue(GameSession session, ArcadeManager mgr) {
        session.scoreRed++;
        killBall(mgr);
        broadcastGoal(session, mgr, /*blueScored*/ false);
        scheduleKickoff(session, mgr, /*kickoffBlue*/ false);
    }

    private static void broadcastGoal(GameSession session, ArcadeManager mgr, boolean blueScored) {
        ArcadePlayer scorer = null, assist = null;
        for (ArcadePlayer ap : session.players.values()) {
            if (ap.hasTag(PlayerTag.EF_GOAL))   scorer  = ap;
            if (ap.hasTag(PlayerTag.EF_ASSIST)) assist  = ap;
        }
        Map<String, String> scratch = scratch(session);
        int lastTeam = parseTeam(scratch.get("__ga_lastTeam"));
        int prevTeam = parseTeam(scratch.get("__ga_prevTeam"));
        int goalTeam = blueScored ? 0 : 1; // 0 = red conceded, 1 = blue conceded
        int gaCode = computeGaCode(lastTeam, prevTeam, goalTeam, assist != null);

        Component title = MiniMessageBuilder.minimessage(blueScored
                ? "<b><blue>GOL!</blue></b>"
                : "<b><red>GOL!</red></b>");
        Title.Times times = Title.Times.times(
                Duration.ofMillis(200), Duration.ofMillis(2000), Duration.ofMillis(200));
        for (Player p : onlineParticipants(session)) {
            p.showTitle(Title.title(title, Component.empty(), times));
            SoundUtils.play(p, "entity.player.levelup", 1.0f, 1.5f);
        }

        if (scorer != null) {
            scorer.stats.merge("goals_scored", 1, Integer::sum);
            String msg;
            if (gaCode == 1) {
                msg = "<red>¡Gol en contra de " + scorer.name + "!</red>";
            } else if (assist != null) {
                msg = "<green>¡GOL! " + scorer.name + " (asistencia: " + assist.name + ")</green>";
            } else {
                msg = "<green>¡GOL! " + scorer.name + "</green>";
            }
            broadcast(mgr, msg);
        } else {
            broadcast(mgr, blueScored ? "<blue>¡GOL!</blue>" : "<red>¡GOL!</red>");
        }
        if (assist != null && (gaCode == 2 || gaCode == 3)) {
            assist.stats.merge("goals_assisted", 1, Integer::sum);
        }

        // Reset attribution so the next goal starts clean.
        clearTags(session, PlayerTag.EF_GOAL, PlayerTag.EF_ASSIST);
        writeHit(session, KEY_LAST_HIT, null);
        writeHit(session, KEY_PREV_HIT, null);
        scratch.remove("__ga_lastTeam");
        scratch.remove("__ga_prevTeam");
    }

    private static void scheduleKickoff(GameSession session, ArcadeManager mgr, boolean kickoffBlue) {
        session.clockOn = false;
        // 4s @ 20t/s = 80t → kickoff_<other>
        mgr.scheduler.scheduler().runTaskLater(mgr.plugin, () -> {
            if (kickoffBlue) EfifaKickoff.kickoffBlue(session, mgr);
            else            EfifaKickoff.kickoffRed(session, mgr);
        }, 80L);
        // 6.5s = 130t later: countdown_3 re-arms the 3..0 chain
        mgr.scheduler.scheduler().runTaskLater(mgr.plugin, () -> {
            session.cdOn = true;
            session.cdTimer = 3;
        }, 130L);
        // After the inner 3/2/1/0 sequence, the clock resumes.
        mgr.scheduler.scheduler().runTaskLater(mgr.plugin, () -> {
            session.cdOn = false;
            session.clockOn = true;
        }, 190L); // 130t + 3*20t
    }

    // -----------------------------------------------------------------
    //  scratch map helpers
    // -----------------------------------------------------------------

    public static UUID readHit(GameSession session, String key) {
        String s = scratch(session).get(key);
        if (s == null) return null;
        try { return UUID.fromString(s); } catch (Exception e) { return null; }
    }

    public static void writeHit(GameSession session, String key, UUID value) {
        Map<String, String> scratch = scratch(session);
        if (value == null) scratch.remove(key);
        else scratch.put(key, value.toString());
    }

    private static Map<String, String> scratch(GameSession session) {
        return SCRATCH.computeIfAbsent(session, k -> new HashMap<>());
    }

    private static int parseTeam(String s) {
        if (s == null) return -1;
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return -1; }
    }

    // -----------------------------------------------------------------
    //  world helpers
    // -----------------------------------------------------------------

    private static Armadillo findBall(ArcadeManager mgr) {
        org.bukkit.World w = Bukkit.getWorld(mgr.arenas.efifaBallSpawn().getWorld().getName());
        if (w == null) return null;
        for (Armadillo a : w.getEntitiesByClass(Armadillo.class)) {
            if (a.getScoreboardTags().contains(EfifaBall.BALON_TAG)) return a;
        }
        return null;
    }

    private static void killBall(ArcadeManager mgr) {
        Armadillo a = findBall(mgr);
        if (a != null) a.remove();
    }

    private static void clearTags(GameSession session, PlayerTag... tags) {
        for (ArcadePlayer ap : session.players.values()) {
            for (PlayerTag t : tags) {
                ap.removeTag(t);
                ap.removeScoreboardTag(t);
            }
        }
    }

    private static int teamId(GameSession session, ArcadeManager mgr, UUID who) {
        if (who == null) return -1;
        Player p = Bukkit.getPlayer(who);
        if (p == null) return -1;
        String tn = TeamUtils.teamNameOf(p);
        if ("ef_red".equals(tn)) return 0;
        if ("ef_blue".equals(tn)) return 1;
        return -1;
    }

    private static Collection<? extends Player> onlineParticipants(GameSession session) {
        List<Player> out = new ArrayList<>();
        for (UUID u : session.players.keySet()) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) out.add(p);
        }
        return out;
    }

    private static void broadcast(ArcadeManager mgr, String miniMessage) {
        Component c = MiniMessageBuilder.minimessage(miniMessage);
        for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(c);
    }
}
