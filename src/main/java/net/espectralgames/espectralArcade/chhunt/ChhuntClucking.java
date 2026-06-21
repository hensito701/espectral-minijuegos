package net.espectralgames.espectralArcade.chhunt;

import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Per-tick "clucking" emitter for chickens.
 *
 * <p>Each chicken has its own per-player clock counter that increments
 * every tick; when the counter reaches the chicken's randomly-rolled timer
 * (80..180 ticks), we play {@code entity.chicken.ambient} at vol=2 pitch=1
 * and roll a new timer (resetting the clock to 0).
 *
 * <p>Mirrors {@code chhunt:mechanics/clucking.mcfunction} 1:1.
 */
public final class ChhuntClucking {

    private ChhuntClucking() {}

    /**
     * Tick every chicken's clucking counter. Idempotent and side-effect-free
     * for non-chhunt sessions.
     */
    public static void tick(GameSession session, ArcadeManager mgr) {
        if (session == null || mgr == null) return;
        if (!session.clockOn) return;
        if (session.chickens.isEmpty()) return;

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (UUID id : session.chickens) {
            ArcadePlayer ap = mgr.player(id);
            if (ap == null) continue;
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;

            // First-time initialisation.
            Integer clock = ap.cluckingClock.get("chhunt");
            Integer timer = ap.cluckingTimer.get("chhunt");
            if (clock == null) clock = 0;
            if (timer == null || timer <= 0) {
                timer = rng.nextInt(80, 181);
                ap.cluckingTimer.put("chhunt", timer);
                ap.cluckingClock.put("chhunt", 0);
                clock = 0;
            }

            clock++;
            ap.cluckingClock.put("chhunt", clock);

            if (clock >= timer) {
                // Fire the cluck.
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_CHICKEN_AMBIENT, 2.0f, 1.0f);
                // Roll next timer and reset clock.
                ap.cluckingTimer.put("chhunt", rng.nextInt(80, 181));
                ap.cluckingClock.put("chhunt", 0);
            }
        }
    }

    /** Used by ChhuntGame#onEnd / onSalvage to reset per-chicken timers. */
    public static void resetAll(GameSession session, ArcadeManager mgr) {
        if (session == null || mgr == null) return;
        for (UUID id : session.chickens) {
            ArcadePlayer ap = mgr.player(id);
            if (ap == null) continue;
            ap.cluckingClock.remove("chhunt");
            ap.cluckingTimer.remove("chhunt");
        }
    }

    /** Touched type so IDE refactors keep the PlayerTag import live. */
    @SuppressWarnings("unused")
    private static PlayerTag tag() { return PlayerTag.CH_CHICKEN; }
}
