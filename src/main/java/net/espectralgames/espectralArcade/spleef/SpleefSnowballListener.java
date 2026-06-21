package net.espectralgames.espectralArcade.spleef;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.PlayerTag;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Stub listener for spleef snowballs and arrows.
 *
 * <p>Round 2 ships a debug-only handler. Round 3 fills in the actual 6-direction
 * snow-block detection per PLAN §4.3:
 * <ol>
 *   <li>{@code offset (0, 0)}</li>
 *   <li>{@code offset (±0.65, ±0.7)} — the 4 diagonals on the impact plane</li>
 * </ol>
 * On hit, {@code fill air} the matched snow_block and increment the player's
 * snowball_hit stat.
 */
public final class SpleefSnowballListener implements Listener {

    /** Players currently tracked for per-player block_count tracking. */
    private final Set<UUID> tracking = new HashSet<>();

    public SpleefSnowballListener() {}

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        // TODO round 3: 6-direction snow_block detection + fill air.
        //   For each direction (±0.65 x, ±0.7 y) plus the centre, sample the
        //   block at projectile.getLocation().add(...). If it's SNOW_BLOCK,
        //   set to air and increment shooter.getStatistic(Statistic.BLOCK_MINED)
        //   or the per-player stats map.
        EspectralArcade.LOGGER.debug("Spleef snowball hit (stub): {}", event.getEntity().getType());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof Snowball sb)) return;
        if (!(sb.getShooter() instanceof Player p)) return;
        if (!p.getScoreboardTags().contains(PlayerTag.SPLEEF.tag())) return;
        // TODO round 3: stamp PDC marker so onProjectileHit can identify spleef throws.
        EspectralArcade.LOGGER.debug("Spleef snowball launch (stub): {}", p.getName());
    }

    /**
     * Reference helper used by round-3 wiring — kept here so the package
     * compiles standalone. Returns whether {@code b} is a spleef-breakable
     * snow block at {@code loc}.
     */
    @SuppressWarnings("unused")
    private static boolean isBreakableSnow(Block b) {
        return b != null && b.getType() == Material.SNOW_BLOCK;
    }

    /** Reference helper kept for round-3. */
    @SuppressWarnings("unused")
    private static boolean isSpleefParticipant(Player p) {
        return p != null && p.getScoreboardTags().contains(PlayerTag.SPLEEF.tag());
    }

    /** Reference helper kept for round-3 (Bukkit API smoke import). */
    @SuppressWarnings("unused")
    private static Location safeLoc() {
        return new Location(Bukkit.getWorlds().get(0), 0, 100, 0);
    }
}