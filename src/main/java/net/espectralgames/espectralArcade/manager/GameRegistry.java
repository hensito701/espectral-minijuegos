package net.espectralgames.espectralArcade.manager;

import net.espectralgames.espectralArcade.EspectralArcade;

/**
 * Mirror of UHC's {@code ScenariosRegistry} — populates one slot per Arcade game.
 *
 * <p>Round 1 declares the slots as {@code Object} (the {@code MinigameGame} interface
 * is defined in round 2). Each {@code init()} lookup uses {@code Class.forName(...)}
 * so missing implementations are tolerated and a single warning is logged; once the
 * game-specific packages ship, this will pick them up automatically.
 */
public final class GameRegistry {

    public static Object LOBBY;
    public static Object ANVILSTORM;
    public static Object SPLEEF;
    public static Object SUMO;
    public static Object TNTRUN;
    public static Object CHHUNT;
    public static Object EFIFA;

    private GameRegistry() {}

    /**
     * Populate every slot by reflection. Each game class is loaded by FQCN so that
     * round 2 can introduce the implementation without round 1 having to know it.
     * A missing class logs "Game <ns> pending implementation (round 2)" and is skipped.
     */
    public static void init() {
        EspectralArcade.LOGGER.info("Registering Arcade games (round 1: reflective wiring)");

        LOBBY      = tryLoad("lobby.LobbyManager");
        ANVILSTORM = tryLoad("anvilstorm.AnvilstormGame");
        SPLEEF     = tryLoad("spleef.SpleefGame");
        SUMO       = tryLoad("sumo.SumoGame");
        TNTRUN     = tryLoad("tntrun.TntrunGame");
        CHHUNT     = tryLoad("chhunt.ChhuntGame");
        EFIFA      = tryLoad("efifa.EfifaGame");

        // Defensive: register() what we managed to load so the manager knows about them.
        // (LobbyManager registers itself on construct, so it's already wired.)
        if (LOBBY != null)      register(LOBBY);
        if (ANVILSTORM != null) register(ANVILSTORM);
        if (SPLEEF != null)     register(SPLEEF);
        if (SUMO != null)       register(SUMO);
        if (TNTRUN != null)     register(TNTRUN);
        if (CHHUNT != null)     register(CHHUNT);
        if (EFIFA != null)      register(EFIFA);
    }

    private static Object tryLoad(String relativePath) {
        String fqcn = "net.espectralgames.espectralArcade." + relativePath;
        try {
            Class<?> cls = Class.forName(fqcn);
            return cls.getDeclaredConstructor().newInstance();
        } catch (ClassNotFoundException e) {
            EspectralArcade.LOGGER.warn("Game {} pending implementation (round 2)", relativePath);
            return null;
        } catch (ReflectiveOperationException e) {
            EspectralArcade.LOGGER.warn("Failed to instantiate {}: {}", relativePath, e.getMessage());
            return null;
        } catch (NoClassDefFoundError e) {
            EspectralArcade.LOGGER.warn("Game {} pending implementation (round 2)", relativePath);
            return null;
        }
    }

    /**
     * Hook for round 2: every loaded game calls this on its constructor. For round 1
     * we just log so the wiring is observable in dev logs.
     */
    public static void register(Object game) {
        if (game == null) return;
        String cls = game.getClass().getSimpleName();
        EspectralArcade.LOGGER.info("Game registered: {}", cls);
        // TODO round 2: plugin.registerGame((MinigameGame) game);
    }
}
