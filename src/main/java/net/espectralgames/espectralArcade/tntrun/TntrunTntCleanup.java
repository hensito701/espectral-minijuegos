package net.espectralgames.espectralArcade.tntrun;

import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.util.Region;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.manager.GameSession;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Pure helpers for TNT-Run fuse cleanup. Extracted so the fuse-counter logic
 * can be unit-tested without Bukkit (round 2 ships the body; round 3 wires the
 * listener into {@code TNTPrimed} spawn events).
 *
 * <p>Mirrors datapack {@code tntrun:mechanics/remove_tnt} (PLAN §4.5):
 * every tick, every TNT entity in the arena gets {@code fuse_time += 1};
 * at {@code fuse_time >= 6}, fill a 1-block cube around it with air and remove
 * the entity.
 */
public final class TntrunTntCleanup {

    /** Fuse threshold after which a TNT is auto-dissolved. */
    public static final int FUSE_THRESHOLD = 6;

    /** Default starting fuse_time for a fresh TNT. */
    public static final int FUSE_START = 0;

    /** PDC key (under the {@code arcade} namespace) — round-3 listener writes here. */
    public static final String PDC_FUSE_TIME = "fuse_time";

    private TntrunTntCleanup() {}

    /**
     * Resolve the per-entity fuse_time for {@code key} from {@code map}, defaulting to 0.
     */
    public static int fuseTime(Map<UUID, Integer> map, UUID key) {
        if (map == null || key == null) return FUSE_START;
        return map.getOrDefault(key, FUSE_START);
    }

    /**
     * Compute the next fuse_time (current + 1).
     */
    public static int incrementFuseTime(Map<UUID, Integer> map, UUID key) {
        int next = fuseTime(map, key) + 1;
        if (map != null) map.put(key, next);
        return next;
    }

    /**
     * True if {@code fuseTime} has crossed the cleanup threshold.
     */
    public static boolean shouldDissolve(int fuseTime) {
        return fuseTime >= FUSE_THRESHOLD;
    }

    /**
     * Walk every TNT-primed entity in the arena, increment its per-entity
     * fuse_time, and when it crosses the threshold:
     * <ol>
     *   <li>fill a 1-block cube around it with air</li>
     *   <li>remove the entity</li>
     * </ol>
     *
     * <p>Fuse state is held on the {@link GameSession} via
     * {@link GameSession#tntrunFuseTimes} (added in round 2).
     */
    public static void removeStaleTnt(GameSession session,
                                      net.espectralgames.espectralArcade.manager.ArcadeManager mgr) {
        if (session == null || mgr == null) return;
        EspectralArcade plugin = mgr.plugin;
        if (plugin == null) return;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());
        if (world == null) return;

        NamespacedKey fuseKey = new NamespacedKey(plugin, PDC_FUSE_TIME);

        for (Entity e : world.getEntitiesByClass(TNTPrimed.class)) {
            if (!(e instanceof TNTPrimed tnt) || tnt.isDead()) continue;

            UUID id = tnt.getUniqueId();
            // Prefer PDC-backed fuse_time if present (round-3 listener sets it on spawn).
            int current = readFuseTime(tnt, fuseKey, session.tntrunFuseTimes, id);

            int next = incrementFuseTime(session.tntrunFuseTimes, id);
            // Mirror back to PDC so the value is observable cross-system.
            tnt.getPersistentDataContainer().set(fuseKey, PersistentDataType.INTEGER, next);

            if (shouldDissolve(next)) {
                Location loc = tnt.getLocation();
                int x = loc.getBlockX();
                int y = loc.getBlockY();
                int z = loc.getBlockZ();
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            Location bl = new Location(world, x + dx, y + dy, z + dz);
                            if (bl.getBlock().getType() == Material.TNT) {
                                bl.getBlock().setType(Material.AIR);
                            }
                        }
                    }
                }
                tnt.remove();
                if (session.tntrunFuseTimes != null) session.tntrunFuseTimes.remove(id);
            }
        }
    }

    private static int readFuseTime(TNTPrimed tnt, NamespacedKey fuseKey,
                                    Map<UUID, Integer> map, UUID id) {
        PersistentDataContainer pdc = tnt.getPersistentDataContainer();
        if (pdc.has(fuseKey, PersistentDataType.INTEGER)) {
            return pdc.getOrDefault(fuseKey, PersistentDataType.INTEGER, FUSE_START);
        }
        return fuseTime(map, id);
    }

    /** Convenience accessor — round-3 will be the only direct caller. */
    public static Map<UUID, Integer> newFuseMap() {
        return new HashMap<>();
    }

    /** Game enum passthrough for round-3 tests. */
    public static ArcadeGame game() {
        return ArcadeGame.TNTRUN;
    }

    /** Reference helper — round-3 checks if a player is on the upper tntrun floor. */
    @SuppressWarnings("unused")
    private static boolean onUpperFloor(Player p, Region upper) {
        return p != null && upper != null && upper.contains(p.getLocation());
    }

    /** Reference helper for round-3: namespace string of the {@code tntrun} tag. */
    @SuppressWarnings("unused")
    public static String playerTagName() {
        return PlayerTag.TNTRUN.tag();
    }
}