package net.espectralgames.espectralArcade.efifa;

import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.espectralgames.espectralArcade.util.SoundUtils;
import net.espectralgames.espectralArcade.util.Spreadplayers;
import net.espectralgames.espectralArcade.util.TeamUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;


/**
 * Kickoff placement for the two teams. Mirrors the datapack's
 * {@code efifa:kickoff_red / kickoff_blue} functions: spreadplayers each
 * team, randomly TP a captain to the ball drop spot, freeze movement and
 * jump, fill the barrier walls, then clear per-player goal/assist tags,
 * reset inventory, give the kit, and summon the ball.
 */
public final class EfifaKickoff {

    /** Default z range for the kickoff barrier walls (datapack default 55..95). */
    private static final int BARRIER_Y_MIN = 100;
    private static final int BARRIER_Y_MAX = 119;
    private static final int BARRIER_X_OFFSET = 6;

    /** Default drop spot for the ball — {0, 100, 76} per PLAN §4.7. */
    private static final double DROP_X = 0.0d;
    private static final double DROP_Y = 100.0d;
    private static final double DROP_Z = 76.0d;

    private EfifaKickoff() {}

    /**
     * Spread ef_red, freeze everyone, drop the ball, fill the barriers.
     */
    public static void kickoffRed(GameSession session, ArcadeManager mgr) {
        performKickoff(session, mgr, /*captainTeam*/ "ef_red",
                mgr.arenas.efifaRedKickoffSpread());
    }

    /**
     * Spread ef_blue, freeze everyone, drop the ball, fill the barriers.
     */
    public static void kickoffBlue(GameSession session, ArcadeManager mgr) {
        performKickoff(session, mgr, /*captainTeam*/ "ef_blue",
                mgr.arenas.efifaBlueKickoffSpread());
    }

    private static void performKickoff(GameSession session, ArcadeManager mgr,
                                       String captainTeam, Location spreadCenter) {
        // 1. Spread each team at its assigned anchor.
        World w = Bukkit.getWorld(spreadCenter.getWorld().getName());
        if (w == null) return;

        Collection<? extends Player> red = teamOnline(session, "ef_red");
        Collection<? extends Player> blue = teamOnline(session, "ef_blue");
        Spreadplayers.spread(w, red,  spreadCenter.getX(), spreadCenter.getZ(), 2, 8, false);
        // ef_blue mirror: anchor at (x*=-1, z) of redKickoffSpread if needed.
        Location blueAnchor = mgr.arenas.efifaBlueKickoffSpread();
        Spreadplayers.spread(w, blue, blueAnchor.getX(), blueAnchor.getZ(), 2, 8, false);

        // 2. Random captain from the captainTeam to (0, 100, 76).
        List<Player> captains = new ArrayList<>(captainTeam.equals("ef_red") ? red : blue);
        if (!captains.isEmpty()) {
            Player captain = captains.get(ThreadLocalRandom.current().nextInt(captains.size()));
            Location drop = new Location(w, DROP_X, DROP_Y, DROP_Z);
            captain.teleportAsync(drop);
        }

        // 3. Freeze everyone: movement_speed=0, jump_strength=0.
        for (UUID uuid : session.players.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;
            AttributeInstance ms = p.getAttribute(Attribute.MOVEMENT_SPEED);
            if (ms != null) ms.setBaseValue(0.0d);
            AttributeInstance js = p.getAttribute(Attribute.JUMP_STRENGTH);
            if (js != null) js.setBaseValue(0.0d);
        }

        // 4. Fill barrier walls at x = ±6 from y=100..119 z=55..95.
        int[] zr = mgr.arenas.efifaKickoffBarrierZRange();
        fillBarrier(w,  BARRIER_X_OFFSET, zr[0], zr[1]);
        fillBarrier(w, -BARRIER_X_OFFSET, zr[0], zr[1]);

        // 5. Clear ef_goal/ef_assist tags, reset last_hit/prev_hit.
        for (ArcadePlayer ap : session.players.values()) {
            ap.removeTag(PlayerTag.EF_GOAL);
            ap.removeTag(PlayerTag.EF_ASSIST);
            ap.removeScoreboardTag(PlayerTag.EF_GOAL);
            ap.removeScoreboardTag(PlayerTag.EF_ASSIST);
        }
        EfifaScoring.writeHit(session, EfifaScoring.KEY_LAST_HIT, null);
        EfifaScoring.writeHit(session, EfifaScoring.KEY_PREV_HIT, null);

        // 6. Reset inventory, give kit.
        for (UUID uuid : session.players.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;
            p.getInventory().clear();
            p.getInventory().setItemInOffHand(null);
            EfifaItems.giveKit(session, mgr, mgr.player(uuid));
        }

        // 7. Summon the ball.
        Location ballSpawn = mgr.arenas.efifaBallSpawn();
        EfifaBall.summonBall(w, ballSpawn);

        // 8. Tellraw "YA!" cue.
        Component msg = MiniMessageBuilder.minimessage("<b><green>¡YA!</green></b>");
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(msg);
            SoundUtils.play(p, "entity.experience_orb.pickup", 1.0f, 1.2f);
        }
    }

    private static Collection<? extends Player> teamOnline(GameSession session, String team) {
        List<Player> out = new ArrayList<>();
        for (UUID u : session.players.keySet()) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            if (team.equals(TeamUtils.teamNameOf(p))) out.add(p);
        }
        return out;
    }

    private static void fillBarrier(World w, int x, int zMin, int zMax) {
        for (int y = BARRIER_Y_MIN; y <= BARRIER_Y_MAX; y++) {
            for (int z = zMin; z <= zMax; z++) {
                Block b = w.getBlockAt(x, y, z);
                b.setType(Material.BARRIER, false);
            }
        }
    }
}
