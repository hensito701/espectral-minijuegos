package net.espectralgames.espectralArcade.util;

import net.espectralgames.espectralArcade.api.PlayerTag;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * Bulk scoreboard-tag helpers. The in-memory {@link net.espectralgames.espectralArcade.api.ArcadePlayer}
 * enum set is the hot path; this util mirrors those mutations onto Paper's
 * {@code Player#addScoreboardTag(String)} so datapack {@code @a[tag=…]} selectors
 * still match.
 */
public final class TagUtils {

    private TagUtils() {}

    public static void addAll(Player p, Collection<PlayerTag> tags) {
        if (p == null || tags == null) return;
        for (PlayerTag t : tags) p.addScoreboardTag(t.tag());
    }

    public static void removeAll(Player p, Collection<PlayerTag> tags) {
        if (p == null || tags == null) return;
        for (PlayerTag t : tags) p.removeScoreboardTag(t.tag());
    }

    /**
     * Mirror of the datapack's {@code @a[tag=!admin]} bypass.
     */
    public static boolean hasAdmin(Player p) {
        if (p == null) return false;
        return p.getScoreboardTags().contains(PlayerTag.ADMIN.tag());
    }
}
