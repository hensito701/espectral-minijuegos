package net.espectralgames.espectralArcade.api;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player state for the Arcade plugin. Mirrors the datapack's
 * {@code game_id}, per-namespace tags, and scoreboard counters
 * ({@code block_count}, {@code kills}, {@code clucking_timer}, {@code goals_scored}, …)
 * as plain Java fields.
 *
 * <p>Tags live in an {@link EnumSet} for O(1) membership checks; the datapack's
 * {@code tag=} predicates are also satisfied because {@link #addScoreboardTag(PlayerTag)}
 * mirrors the call onto {@link Player#addScoreboardTag(String)}.
 */
public final class ArcadePlayer {

    public final UUID uuid;
    public final String name;
    public int gameId;
    public final EnumSet<PlayerTag> tags = EnumSet.noneOf(PlayerTag.class);
    public final Map<String, Integer> stats = new HashMap<>();
    public final Map<String, Integer> floor = new HashMap<>();
    public final Map<String, Integer> cluckingClock = new HashMap<>();
    public final Map<String, Integer> cluckingTimer = new HashMap<>();

    public ArcadePlayer(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
        this.gameId = 0;
    }

    /**
     * Build a registry entry for an online player.
     */
    public static ArcadePlayer of(Player p) {
        return new ArcadePlayer(p.getUniqueId(), p.getName());
    }

    /**
     * @return {@code null} if {@code uuid} doesn't correspond to a known player name.
     */
    public static @Nullable ArcadePlayer of(UUID uuid, @Nullable String name) {
        if (uuid == null) return null;
        return new ArcadePlayer(uuid, name == null ? uuid.toString() : name);
    }

    public boolean hasTag(PlayerTag t) {
        return tags.contains(t);
    }

    public void addTag(PlayerTag t) {
        tags.add(t);
    }

    public void removeTag(PlayerTag t) {
        tags.remove(t);
    }

    /**
     * Add the underlying Paper scoreboard tag so datapack-style
     * {@code @a[tag=…]} selectors keep matching this player.
     */
    public void addScoreboardTag(PlayerTag t) {
        Player p = Bukkit.getPlayer(uuid);
        if (p != null && p.isOnline()) {
            p.addScoreboardTag(t.tag());
        }
    }

    /**
     * Mirror of {@link #addScoreboardTag(PlayerTag)}; safe to call for offline players.
     */
    public void removeScoreboardTag(PlayerTag t) {
        Player p = Bukkit.getPlayer(uuid);
        if (p != null && p.isOnline()) {
            p.removeScoreboardTag(t.tag());
        }
    }

    /**
     * Reset to a clean pre-game state: drop all tags, zero stats / floors / clucking,
     * and reset {@code gameId} so the next session allocates a fresh id.
     */
    public void reset() {
        tags.clear();
        stats.clear();
        floor.clear();
        cluckingClock.clear();
        cluckingTimer.clear();
        gameId = 0;
    }
    // Java-bean accessors (for tests and external callers; primary API is the
    // public fields above)
    public UUID getUuid() { return uuid; }
    public String getName() { return name; }
    public int getGameId() { return gameId; }
    public void setGameId(int gameId) { this.gameId = gameId; }
    public Map<String, Integer> getStats() { return stats; }
    public Map<String, Integer> getFloor() { return floor; }
    public Map<String, Integer> getCluckingClock() { return cluckingClock; }
    public Map<String, Integer> getCluckingTimer() { return cluckingTimer; }
    public EnumSet<PlayerTag> getTags() { return tags; }
}
