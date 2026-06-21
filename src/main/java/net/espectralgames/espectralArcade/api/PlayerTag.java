package net.espectralgames.espectralArcade.api;

import org.jetbrains.annotations.Nullable;

/**
 * Every datapack scoreboard tag used across the 7 namespaces, mirrored 1:1 in Java.
 *
 * <p>Use {@link ArcadePlayer#addTag(PlayerTag)} / {@link ArcadePlayer#hasTag(PlayerTag)} for
 * the in-memory hot path, and {@link ArcadePlayer#addScoreboardTag(PlayerTag)} when the
 * datapack's {@code tag=} selector must match the underlying Paper-API
 * {@code Player#getScoreboardTags()}.
 */
public enum PlayerTag {
    ANVILSTORM("anvilstorm"),
    SPLEEF("spleef"),
    SUMO("sumo"),
    TNTRUN("tntrun"),
    CHHUNT("chhunt"),
    CH_CHICKEN("ch_chicken"),
    CH_HUNTER("ch_hunter"),
    CH_DISPLAY_HUNTER("ch_display_hunter"),
    EFIFA("efifa"),
    EF_RED("ef_red"),
    EF_BLUE("ef_blue"),
    EF_WAITING("ef_waiting"),
    EF_GOAL("ef_goal"),
    EF_ASSIST("ef_assist"),
    EF_DISPLAY_RED("ef_display_red"),
    EF_DISPLAY_BLUE("ef_display_blue"),
    ADMIN("admin");

    private final String tag;

    PlayerTag(String tag) {
        this.tag = tag;
    }

    public String tag() {
        return tag;
    }

    /**
     * Resolve an enum constant from its raw tag string (case-sensitive).
     *
     * @param tag the tag, e.g. {@code "ch_chicken"}
     * @return the matching constant, or {@code null} if {@code tag} is null or unknown
     */
    public static @Nullable PlayerTag fromTag(@Nullable String tag) {
        if (tag == null) return null;
        for (PlayerTag t : values()) {
            if (t.tag.equals(tag)) return t;
        }
        return null;
    }
    /**
     * Resolve an enum constant from a Bukkit-style namespaced key, e.g.
     * {@code "espectral:ch_chicken"} (case-insensitive on the tag suffix).
     *
     * <p>The namespace prefix is ignored — only the path component is matched
     * against {@link #tag()}.
     *
     * @param namespace the raw namespace string, may include the
     *                 {@code "espectral:"} prefix or not
     * @return the matching constant, or {@code null} if the input is null
     *         or doesn't match any tag
     */
    public static @Nullable PlayerTag fromNamespace(@Nullable String namespace) {
        if (namespace == null) return null;
        String tail = namespace;
        int colon = namespace.indexOf(':');
        if (colon >= 0 && colon + 1 < namespace.length()) {
            tail = namespace.substring(colon + 1);
        }
        for (PlayerTag t : values()) {
            if (t.tag.equalsIgnoreCase(tail)) return t;
        }
        return null;
    }
}
