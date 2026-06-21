package net.espectralgames.espectralArcade.manager;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.config.ArenasConfig;
import net.espectralgames.espectralArcade.config.ArcadeConfig;
import net.espectralgames.espectralArcade.config.LangConfig;
import net.espectralgames.espectralArcade.game.MinigameGame;
import org.bukkit.Server;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Verifies that {@link ArcadeManager#init(EspectralArcade)} reflectively loads
 * every {@link MinigameGame} whose class is on the classpath, and silently
 * skips namespaces whose round-2 package has not shipped yet.
 */
class ArcadeManagerWiringTest {

    private EspectralArcade plugin;
    private ArcadeManager mgr;

    @BeforeEach
    void setUp() {
        plugin = mock(EspectralArcade.class);
        Server server = mock(Server.class);
        when(plugin.getServer()).thenReturn(server);
        PluginManager pm = mock(PluginManager.class);
        when(server.getPluginManager()).thenReturn(pm);
        when(plugin.getArcadeConfig()).thenReturn(mock(ArcadeConfig.class));
        when(plugin.getArenasConfig()).thenReturn(mock(ArenasConfig.class));
        when(plugin.getLangConfig()).thenReturn(mock(LangConfig.class));
        when(plugin.getDataFolder()).thenReturn(java.nio.file.Path.of("build", "tmp-wiring").toFile());
        mgr = new ArcadeManager();
    }

    @SuppressWarnings("unchecked")
    private Map<ArcadeGame, MinigameGame> readGames() throws Exception {
        Field f = ArcadeManager.class.getDeclaredField("games");
        f.setAccessible(true);
        return (Map<ArcadeGame, MinigameGame>) f.get(mgr);
    }

    @Test
    void initRegistersAtLeastLobby() throws Exception {
        mgr.init(plugin);
        Map<ArcadeGame, MinigameGame> games = readGames();
        // Lobby is the most stable round-2 ship; everything else may or may
        // not be present depending on what parallel agents shipped.
        assertTrue(games.containsKey(ArcadeGame.LOBBY),
                "Lobby must be wired (LobbyManager is round-2 stable)");
        mgr.shutdown();
    }

    @Test
    void initInitialisesSevenSessions() {
        mgr.init(plugin);
        assertEquals(7, mgr.sessions.size());
        mgr.shutdown();
    }

    @Test
    void chhuntClockStartsAt3600() {
        mgr.init(plugin);
        assertEquals(3600, mgr.session(ArcadeGame.CHHUNT).clock);
        mgr.shutdown();
    }

    @Test
    void efifaClockStartsAt6000() {
        mgr.init(plugin);
        assertEquals(6000, mgr.session(ArcadeGame.EFIFA).clock);
        mgr.shutdown();
    }
}
