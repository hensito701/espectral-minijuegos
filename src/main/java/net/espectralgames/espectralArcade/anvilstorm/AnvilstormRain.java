package net.espectralgames.espectralArcade.anvilstorm;

import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;

/**
 * Pure helpers for anvilstorm — extracted so {@link AnvilstormGame} stays readable
 * and so the timing logic is unit-testable without spinning up Bukkit.
 *
 * <p>The datapack spawns 1 base anvil per tick at {@code anvilstorm.anvil_spawn},
 * then adds an extra burst at clock thresholds 200 / 400 / 600 / 800 / 1000.
 * The burst magnitudes are 1, 2, 1, 1, 2 — see
 * {@code docs/PLAN_v1.0.0.md} §4.2 "Anvil pattern".
 */
public final class AnvilstormRain {

    /** Clock threshold for the first "more anvils" burst. */
    public static final int BURST_200  = 200;
    public static final int BURST_400  = 400;
    public static final int BURST_600  = 600;
    public static final int BURST_800  = 800;
    public static final int BURST_1000 = 1000;

    /** Win condition from the datapack: at least 1 second of grace. */
    public static final int WIN_GRACE_TICKS = 20;

    private AnvilstormRain() {}

    /**
     * How many anvils to spawn at the given clock value.
     *
     * <ul>
     *   <li>Below 200 — 1 (base)</li>
     *   <li>At 200 — 2</li>
     *   <li>At 400 — 3</li>
     *   <li>At 600 — 2 (reverts to base + 1)</li>
     *   <li>At 800 — 2</li>
     *   <li>At 1000 — 3</li>
     *   <li>Above 1000 — 1 (base only, the spec ends the burst ladder here)</li>
     * </ul>
     */
    public static int anvilCountForClock(int clock) {
        if (clock >= BURST_1000) return 3;
        if (clock == BURST_800)  return 2;
        if (clock == BURST_600)  return 2;
        if (clock == BURST_400)  return 3;
        if (clock == BURST_200)  return 2;
        return 1;
    }

    /**
     * Whether the clock value triggers a tellraw / sound announcement.
     */
    public static boolean isBurstAnnouncement(int clock) {
        return clock == BURST_200
                || clock == BURST_400
                || clock == BURST_600
                || clock == BURST_800
                || clock == BURST_1000;
    }

    /**
     * Resolve the lang key for the burst announcement at {@code clock}.
     * Returns {@code null} for non-announcement clocks.
     */
    public static String announcementLangKey(int clock) {
        if (clock == BURST_200)  return "more_anvils_200";
        if (clock == BURST_400)  return "more_anvils_400";
        if (clock == BURST_600)  return "more_anvils_600";
        if (clock == BURST_800)  return "more_anvils_800";
        if (clock == BURST_1000) return "more_anvils_1000";
        return null;
    }

    /** Marker namespace for the per-anvil damage PDC value. */
    public static final String PDC_ANVIL_DAMAGE = "anvil_damage";

    /** Default anvil damage (FallHurtAmount=10f from the datapack). */
    public static final double DEFAULT_ANVIL_DAMAGE = 10.0;

    /** Convenience for round-3 code that needs the {@link ArcadeGame} for the session. */
    public static ArcadeGame game() {
        return ArcadeGame.ANVILSTORM;
    }
}