package net.espectralgames.espectralArcade.api;

import org.jetbrains.annotations.Nullable;

/**
 * The 7 namespaces of the Espectral Arcade datapack, mapped to Java.
 *
 * <p>Order is significant for {@code values()}: {@link #LOBBY} is index 0,
 * then the 6 minigames in the order documented in
 * {@code docs/PLAN_v1.0.0.md} §0.
 */
public enum ArcadeGame {
    LOBBY(Integer.MAX_VALUE, Integer.MAX_VALUE, "lobby", "Lobby"),
    ANVILSTORM(2, Integer.MAX_VALUE, "anvilstorm", "Anvilstorm"),
    SPLEEF(2, Integer.MAX_VALUE, "spleef", "Spleef"),
    SUMO(2, Integer.MAX_VALUE, "sumo", "Sumo"),
    TNTRUN(2, Integer.MAX_VALUE, "tntrun", "TNT Run"),
    CHHUNT(3, 16, "chhunt", "Chicken Hunt"),
    EFIFA(6, 50, "efifa", "eFIFA");

    private final int minPlayers;
    private final int maxPlayers;
    private final String namespace;
    private final String displayName;

    ArcadeGame(int minPlayers, int maxPlayers, String namespace, String displayName) {
        this.minPlayers = minPlayers;
        this.maxPlayers = maxPlayers;
        this.namespace = namespace;
        this.displayName = displayName;
    }

    public int minPlayers() {
        return minPlayers;
    }

    public int maxPlayers() {
        return maxPlayers;
    }

    public String namespace() {
        return namespace;
    }

    public String displayName() {
        return displayName;
    }

    /**
     * Resolve an enum value from the datapack namespace string (case-sensitive).
     *
     * @param ns the namespace, e.g. {@code "anvilstorm"}
     * @return the matching enum constant, or {@code null} if {@code ns} is null or unknown
     */
    public static @Nullable ArcadeGame fromNamespace(@Nullable String ns) {
        if (ns == null) return null;
        for (ArcadeGame g : values()) {
            if (g.namespace.equals(ns)) return g;
        }
        return null;
    }

    /**
     * Whether this game's session clock counts up (timer grows) or down (timer shrinks).
     *
     * <ul>
     *     <li>Counts up: anvilstorm, spleef, sumo, tntrun (timer records elapsed time)</li>
     *     <li>Counts down: chhunt, efifa, lobby (timer records remaining time)</li>
     * </ul>
     */
    public boolean countsUp() {
        return switch (this) {
            case ANVILSTORM, SPLEEF, SUMO, TNTRUN -> true;
            case LOBBY, CHHUNT, EFIFA -> false;
        };
    }
    // Java-bean accessors (for tests and external callers; primary API is the
    // record-style accessors above)
    public int getMinPlayers() { return minPlayers; }
    public int getMaxPlayers() { return maxPlayers; }
    public String getNamespace() { return namespace; }
    public String getDisplayName() { return displayName; }
}
