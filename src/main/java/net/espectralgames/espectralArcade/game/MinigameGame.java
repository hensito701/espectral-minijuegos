package net.espectralgames.espectralArcade.game;

import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.Collection;

/**
 * Central game interface — one implementation per {@link ArcadeGame}.
 *
 * <p>Mirrors UHC's {@code Scenario} pattern but rooted in the Arcade plugin's
 * per-tick state machine. Round 2 wires each game's {@link #tick} into
 * {@link ArcadeManager#tick()} (round 2 manager branch), and {@link #onStart}
 * / {@link #onEnd} into the host's {@code /arcade start <ns>} command.
 *
 * <p>Every {@code MinigameGame} is also a {@link Listener} so game-specific
 * events (e.g. {@code SpleefSnowballListener}, {@code AnvilDamageListener})
 * can live as nested handlers in the game class itself.
 *
 * <p>Style mirror: {@code net.espectralgames.espectralUHC.game.scens.FlowerPowerScen}.
 */
public interface MinigameGame extends Listener {

    /** The game this implementation drives (e.g. {@link ArcadeGame#ANVILSTORM}). */
    ArcadeGame game();

    /** Initialise state, kit players, schedule the start countdown. */
    void onStart(GameSession session, ArcadeManager mgr);

    /** Per-tick state machine. Called from {@link ArcadeManager#tick()}. */
    void tick(GameSession session, ArcadeManager mgr);

    /** Final state, TP to win location, salvage all participants. */
    void onEnd(GameSession session, ArcadeManager mgr);

    /** Player right-clicked a JOIN sign / used the book entry for this game. */
    void onPlayerJoin(GameSession session, ArcadeManager mgr, Player player);

    /** Player right-clicked a LEAVE sign / disconnected mid-game. */
    void onPlayerLeave(GameSession session, ArcadeManager mgr, Player player);

    /**
     * The 5/4/3/2/1/0 countdown chain finished. Implementations usually
     * flip {@code gameOn=true}, {@code clockOn=true}, and reset {@code clock}.
     */
    void onCountdownEnd(GameSession session, ArcadeManager mgr);

    /**
     * Salvage a stale-id player (their PDC {@code gameId} no longer matches
     * the session's). Mirrors the datapack's {@code <ns>:management/salvage}.
     */
    void onSalvage(GameSession session, ArcadeManager mgr, Player player);
    /**
     * Optional death handler. Default is a no-op; chhunt overrides to split
     * {@code onChickenDeath} vs {@code onHunterDeath}, all other games leave it.
     * Mirrors the {@code <ns>:mechanics/death} datapack function.
     */
    default void onPlayerDeath(GameSession session, ArcadeManager mgr, Player player) {}

    /** Every player currently considered "in" this game's session. */
    Collection<ArcadePlayer> participants(GameSession session);

    /** Display name — defaults to {@link ArcadeGame#displayName()}. */
    default String getName() {
        return game().displayName();
    }

    /** Stable id — defaults to the datapack namespace. */
    default String getID() {
        return game().namespace();
    }
}