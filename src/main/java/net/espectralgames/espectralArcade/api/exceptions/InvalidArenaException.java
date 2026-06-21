package net.espectralgames.espectralArcade.api.exceptions;

import net.espectralgames.espectralArcade.util.Region;

/**
 * Thrown by minigame boot logic when an {@code arenas.yml} block is missing or
 * contradicts the documented datapack coordinate envelope.
 *
 * <p>The {@link #region} field carries the offending {@link Region} (or {@code null}
 * if the problem is purely key-level) so callers can log meaningful diagnostics.
 */
public class InvalidArenaException extends RuntimeException {

    private Region region;

    public InvalidArenaException(String namespace) {
        super("Invalid arena for " + namespace);
    }

    public InvalidArenaException(String namespace, Region region) {
        super("Invalid arena for " + namespace);
        this.region = region;
    }

    public InvalidArenaException(String namespace, Region region, Throwable cause) {
        super("Invalid arena for " + namespace, cause);
        this.region = region;
    }

    public Region getRegion() {
        return region;
    }

    public void setRegion(Region region) {
        this.region = region;
    }
}
