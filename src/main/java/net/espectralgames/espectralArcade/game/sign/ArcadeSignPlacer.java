package net.espectralgames.espectralArcade.game.sign;

import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Tracks per-player "link-hand" sessions used by {@code /arcade linkhand <ns> <join|leave>}.
 *
 * <p>The host runs the command, then right-clicks a sign within 30 seconds while
 * sneaking to bind the sign. The pending entry is removed after the timeout or
 * once the binding succeeds.
 */
public final class ArcadeSignPlacer {

    /** 30 seconds, per the spec. */
    public static final long LINK_DURATION_MS = 30_000L;

    public static final class PendingLink {
        public final ArcadeGame game;
        public final SignType type;
        public final long expiresAt;

        public PendingLink(ArcadeGame game, SignType type, long expiresAt) {
            this.game = game;
            this.type = type;
            this.expiresAt = expiresAt;
        }

        public boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }

    private static final Map<UUID, PendingLink> pending = new HashMap<>();

    private ArcadeSignPlacer() {}

    /**
     * Register a link session for {@code p}. Existing pending entry for the
     * same player is replaced (so re-issuing the command resets the timer).
     * Schedules a 30-second cleanup task to remove the entry if it expires
     * unused.
     */
    public static void startLink(Player p, ArcadeGame g, SignType t) {
        if (p == null || g == null || t == null) return;
        long expiresAt = System.currentTimeMillis() + LINK_DURATION_MS;
        pending.put(p.getUniqueId(), new PendingLink(g, t, expiresAt));
        Plugin plugin = Bukkit.getPluginManager().getPlugin("EspectralArcade");
        if (plugin != null) {
            Bukkit.getScheduler().runTaskLater(plugin,
                    () -> pending.remove(p.getUniqueId()),
                    LINK_DURATION_MS / 50L);
        }
        p.sendMessage(MiniMessageBuilder.minimessage(
                "<dark_gray>[<aqua>Arcade<dark_gray>] <gray>➤ <white>Click derecho en un cartel (sneak) en los próximos 30s para enlazarlo a "
                        + "<aqua>" + g.displayName() + "<white> como <yellow>" + t.name()
                        + "<white>."));
    }

    /**
     * @return the player's pending link if one exists and is still valid.
     */
    public static Optional<PendingLink> get(UUID playerId) {
        if (playerId == null) return Optional.empty();
        PendingLink link = pending.get(playerId);
        if (link == null) return Optional.empty();
        if (link.isExpired()) {
            pending.remove(playerId);
            return Optional.empty();
        }
        return Optional.of(link);
    }

    /**
     * Drop a pending link (e.g. after a successful bind or cancellation).
     */
    public static void clear(UUID playerId) {
        if (playerId != null) pending.remove(playerId);
    }

    /**
     * Test seam: clear every pending entry. Not called in production paths.
     */
    public static void clearAll() {
        pending.clear();
    }
}
