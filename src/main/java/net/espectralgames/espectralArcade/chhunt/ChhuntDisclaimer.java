package net.espectralgames.espectralArcade.chhunt;

import net.espectralgames.espectralArcade.EspectralArcade;
import org.bukkit.Location;
import org.bukkit.World;

import org.slf4j.Logger;

/**
 * Spawns the 8 {@code text_display} entities that warn players about the
 * blindness effect used in this minigame.
 *
 * <p>Mirrors {@code chhunt:management/disclaimer.mcfunction}: 4 text lines × 2
 * rotations (front and back faces) at {@code (-199.5, 111, -80)} area.
 *
 * <p><b>Round 2B TODO:</b> Paper 1.21.11 added the {@code TEXT_DISPLAY}
 * entity, but the public API for setting per-line text + rotation requires
 * the Adventure {@code TextDisplay} interface. Round 3 will wire the actual
 * spawn; for now we log a TODO and skip the spawn so the rest of the
 * minigame compiles and is testable.
 */
public final class ChhuntDisclaimer {

    private static final Logger LOG = EspectralArcade.LOGGER;

    private ChhuntDisclaimer() {}

    /**
     * Spawn the disclaimer text_displays at {@code at}. If the world is null
     * or the {@code TEXT_DISPLAY} entity type is missing (older API), this is
     * a logged no-op.
     *
     * <p>TODO(round3): wire {@code TextDisplay#text(Component)} and the
     * per-entity rotation once the API is pinned in Paper 1.21.11.
     */
    public static void spawn(World w, Location at) {
        if (w == null || at == null) {
            LOG.warn("ChhuntDisclaimer.spawn called with null world/location; skipping");
            return;
        }
        // Defensive: confirm the entity type is registered (Paper 1.21.11+ only).
        try {
            Class.forName("org.bukkit.entity.TextDisplay");
        } catch (ClassNotFoundException missing) {
            LOG.warn("org.bukkit.entity.TextDisplay is unavailable on this server build;"
                    + " chhunt disclaimer skipped (TODO round 3).");
            return;
        }

        LOG.warn("ChhuntDisclaimer.spawn at {}: TODO round 3 — text_displays not yet spawned", at);
        // Round 3 will add:
        //   1. Pre-kill any existing text_displays within 5 blocks.
        //   2. For each of the 4 lines below, summon two text_displays
        //      (one with Rotation=[0F,0F], one with [180F,0F]).
        //   3. Apply TextDisplay#text(lineComponent) and TextDisplay#setLineWidth(500).
    }
}
