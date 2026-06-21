package net.espectralgames.espectralArcade.game.sign;

/**
 * Sign semantics — mirrors the datapack convention where a sign is either
 * a {@code JOIN} (right-click adds the player to the game) or {@code LEAVE}
 * (right-click drops the player from the game).
 */
public enum SignType {
    JOIN,
    LEAVE
}
