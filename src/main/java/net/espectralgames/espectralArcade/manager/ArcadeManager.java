package net.espectralgames.espectralArcade.manager;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.config.ArenasConfig;
import net.espectralgames.espectralArcade.config.ArcadeConfig;
import net.espectralgames.espectralArcade.config.LangConfig;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import net.espectralgames.espectralArcade.game.MinigameGame;
import org.bukkit.boss.BossBar;
import net.espectralgames.espectralArcade.util.BossBarUtils;
import org.bukkit.boss.KeyedBossBar;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Central runtime registry: one instance per server, owns the
 * {@link GameSession sessions}, the player roster, and the bossbar pool.
 *
 * <p>Round 1 ships the storage and the 1-tick / 1-second scheduling. Round 2
 * (game-specific packages) wires the actual per-game behavior.
 */
public final class ArcadeManager {

    private static ArcadeManager instance;

    public static ArcadeManager getInstance() {
        return instance;
    }

    public EspectralArcade plugin;
    public LangConfig lang;
    public ArenasConfig arenas;
    public ArcadeConfig config;
    public TickScheduler scheduler;

    public final Map<ArcadeGame, GameSession> sessions = new EnumMap<>(ArcadeGame.class);
    public final Map<UUID, ArcadePlayer> players = new HashMap<>();
    public final Map<NamespacedKey, KeyedBossBar> bossbars = new HashMap<>();
    /** Per-game state machine, populated reflectively by {@link #init(EspectralArcade)}. */
    public final Map<ArcadeGame, MinigameGame> games = new EnumMap<>(ArcadeGame.class);

    public ArcadeManager() {
        // No-arg constructor for reflective creation paths. Real init happens in init().
    }

    /**
     * Bootstrap the manager. Must be called once from
     * {@link EspectralArcade#onEnable()} after {@code plugin.saveDefaultConfig()} etc.
     */
    public void init(EspectralArcade plugin) {
        instance = this;
        this.plugin = plugin;
        this.lang = plugin.getLangConfig();
        this.arenas = plugin.getArenasConfig();
        this.config = plugin.getArcadeConfig();
        this.scheduler = new TickScheduler(plugin);

        // Build one session per game (lobby + the 6 minigames).
        for (ArcadeGame g : ArcadeGame.values()) {
            sessions.put(g, new GameSession(g));
        }

        // Pre-create the long-lived bossbars. Round 2 wires them into actual games.
        KeyedBossBar chhuntBar = buildBossbar("chhunt_bossbar", "Chicken Hunt", BarColor.RED, BarStyle.SEGMENTED_10, 180);
        KeyedBossBar efifaBar  = buildBossbar("efifa_bossbar",  "eFIFA",         BarColor.BLUE, BarStyle.SEGMENTED_20, 300);
        bossbars.put(chhuntBar.getKey(), chhuntBar);
        bossbars.put(efifaBar.getKey(),  efifaBar);
        sessions.get(ArcadeGame.CHHUNT).bossbar = chhuntBar;
        sessions.get(ArcadeGame.EFIFA).bossbar  = efifaBar;

        // Round 3 wiring: reflective load of each game's MinigameGame impl. The
        // contract is "one class per namespace under the matching package", but
        // round 2 may not have shipped all of them; missing classes log a single
        // warning and are skipped so the manager still boots.
        loadGame(ArcadeGame.LOBBY,      "lobby.LobbyManager");
        loadGame(ArcadeGame.ANVILSTORM, "anvilstorm.AnvilstormGame");
        loadGame(ArcadeGame.SPLEEF,     "spleef.SpleefGame");
        loadGame(ArcadeGame.SUMO,       "sumo.SumoGame");
        loadGame(ArcadeGame.TNTRUN,     "tntrun.TntrunGame");
        loadGame(ArcadeGame.CHHUNT,     "chhunt.ChhuntGame");
        loadGame(ArcadeGame.EFIFA,      "efifa.EfifaGame");

        // Countdown-clock defaults from the datapack: chhunt = 3 min, efifa = 5 min.
        sessions.get(ArcadeGame.CHHUNT).clock = 3600;
        sessions.get(ArcadeGame.EFIFA).clock  = 6000;

        this.scheduler.start();
        EspectralArcade.LOGGER.info("ArcadeManager initialised: {} sessions, {} bossbars, {} games",
                sessions.size(), bossbars.size(), games.size());
    }

    private KeyedBossBar buildBossbar(String key, String title, BarColor color, BarStyle style, double max) {
        NamespacedKey nk = new NamespacedKey(plugin, key);
        KeyedBossBar bar = Bukkit.createBossBar(nk, title, color, style);
        BossBarUtils.setScaledProgress(bar, 0, max);
        return bar;
    }

    /**
     * Tear down: stop the scheduler, remove bossbars, clear sessions.
     */
    public void shutdown() {
        if (scheduler != null) scheduler.stop();
        for (BossBar bar : bossbars.values()) {
            Bukkit.getOnlinePlayers().forEach(bar::removePlayer);
            bar.removeAll();
        }
        bossbars.clear();
        for (GameSession s : sessions.values()) {
            s.teardown();
        }
        sessions.clear();
        players.clear();
        instance = null;
        EspectralArcade.LOGGER.info("ArcadeManager shut down");
    }

    /**
     * Per-server-tick hook. Round 3 dispatches to each game's {@code tick}
     * implementation for every active session. Inactive sessions are skipped
     * so the manager pays no cost when nothing is running.
     */
    public void tick() {
        for (GameSession s : sessions.values()) {
            if (!s.isActive()) continue;
            MinigameGame g = games.get(s.game);
            if (g != null) g.tick(s, this);
        }
    }

    /**
     * Per-second (20-tick) hook. Decrements the per-session countdown clock and
     * fires each game's {@code onCountdownEnd} on the tick the countdown hits 0.
     */
    public void secondTick() {
        for (GameSession s : sessions.values()) {
            if (!s.isActive()) continue;

            if (s.cdOn && s.cdTimer > 0) {
                s.cdTimer--;
                if (s.cdTimer == 0) {
                    MinigameGame g = games.get(s.game);
                    if (g != null) g.onCountdownEnd(s, this);
                }
            }

            if (s.gameOn && s.clockOn) {
                if (s.game.countsUp()) {
                    if (s.clock > 0) s.clock++;
                } else {
                    if (s.clock > 0) s.clock--;
                }
            }
        }
    }
    /**
     * Register a player into the manager's roster (called from
     * {@code LobbyListener#onPlayerJoin} in round 2).
     */
    public void registerPlayer(Player p) {
        if (p == null) return;
        players.put(p.getUniqueId(), ArcadePlayer.of(p));
    }

    /**
     * Drop a player from the roster. Round 2 will also iterate every
     * {@link GameSession} and salvage stale-id participants.
     */
    public void unregisterPlayer(Player p) {
        if (p == null) return;
        players.remove(p.getUniqueId());
        for (GameSession s : sessions.values()) {
            s.players.remove(p.getUniqueId());
        }
    }

    public GameSession session(ArcadeGame g) {
        return sessions.get(g);
    }

    public Collection<ArcadePlayer> players() {
        return players.values();
    }

    public boolean isInGame(Player p, ArcadeGame g) {
        if (p == null || g == null) return false;
        GameSession s = sessions.get(g);
        return s != null && s.players.containsKey(p.getUniqueId());
    }

    public ArcadePlayer player(UUID uuid) {
        return players.get(uuid);
    }

    public KeyedBossBar bossbar(NamespacedKey key) {
        return bossbars.get(key);
    }
    // ---------------------------------------------------------------
    //  Round 3 wiring — per-game registry, force-start/stop, host helpers
    // ---------------------------------------------------------------

    /**
     * Register a {@link MinigameGame} implementation for the given namespace.
     * Round-2 constructors call this; round-3 reflective {@link #init(EspectralArcade)}
     * also uses it after each {@code Class.forName(...).newInstance()}.
     */
    public void registerGame(MinigameGame g) {
        if (g == null) return;
        games.put(g.game(), g);
        if (g instanceof org.bukkit.event.Listener l) {
            plugin.getServer().getPluginManager().registerEvents(l, plugin);
        }
    }

    /**
     * Resolve the registered {@link MinigameGame} for a namespace, or {@code null}
     * if round 2 hasn't shipped that package yet.
     */
    public MinigameGame game(ArcadeGame g) {
        return g == null ? null : games.get(g);
    }

    /**
     * Reflective load of a single game class. Tolerates missing classes so a
     * half-shipped round-2 build still boots the manager.
     */
    private void loadGame(ArcadeGame ns, String relativePath) {
        String fqcn = "net.espectralgames.espectralArcade." + relativePath;
        try {
            Class<?> cls = Class.forName(fqcn);
            Object inst = cls.getDeclaredConstructor().newInstance();
            if (inst instanceof MinigameGame mg) {
                registerGame(mg);
                EspectralArcade.LOGGER.info("Round-3 wired game: {}", fqcn);
            } else {
                EspectralArcade.LOGGER.warn("{} is not a MinigameGame; skipping", fqcn);
            }
        } catch (ClassNotFoundException | NoClassDefFoundError e) {
            EspectralArcade.LOGGER.info("Game {} pending implementation; skipping tick wiring", ns.namespace());
        } catch (ReflectiveOperationException e) {
            EspectralArcade.LOGGER.warn("Failed to instantiate {}: {}", relativePath, e.getMessage());
        }
    }

    /**
     * Host-initiated force-start: drives the same code path as a sign-click, but
     * skips the min-player check (hosts can dry-run a session for testing).
     */
    public boolean forceStart(ArcadeGame g, Player host) {
        if (g == null) return false;
        GameSession s = sessions.get(g);
        MinigameGame impl = games.get(g);
        if (s == null || impl == null) {
            EspectralArcade.LOGGER.warn("forceStart: game {} not wired", g.namespace());
            return false;
        }
        if (s.isActive()) {
            EspectralArcade.LOGGER.info("forceStart: {} already active", g.namespace());
            return false;
        }
        impl.onStart(s, this);
        EspectralArcade.LOGGER.info("forceStart: {} by {}", g.namespace(),
                host == null ? "console" : host.getName());
        return true;
    }

    /**
     * Host-initiated force-stop: cancels scheduled tasks, ends the session via
     * the game's {@code onEnd} hook, and resets per-round counters.
     */
    public boolean forceStop(ArcadeGame g) {
        if (g == null) return false;
        GameSession s = sessions.get(g);
        MinigameGame impl = games.get(g);
        if (s == null) return false;
        s.cancelTasks();
        if (impl != null) impl.onEnd(s, this);
        s.reset();
        EspectralArcade.LOGGER.info("forceStop: {}", g.namespace());
        return true;
    }

    /**
     * Salvage self: drop the player from every session whose {@code gameId}
     * doesn't match the player's PDC {@code gameId}, then re-run the game's
     * {@code onPlayerJoin} for the namespace the player is currently tagged into.
     */
    public boolean rejoin(Player p) {
        if (p == null) return false;
        for (GameSession s : sessions.values()) {
            s.players.remove(p.getUniqueId());
        }
        for (GameSession s : sessions.values()) {
            if (s.game == ArcadeGame.LOBBY) continue;
            if (p.getScoreboardTags().contains(s.game.namespace())) {
                MinigameGame impl = games.get(s.game);
                if (impl != null) {
                    impl.onPlayerJoin(s, this, p);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Iterate every active session and salvage any participant whose PDC
     * {@code gameId} does not match the current session {@code gameId}. This is
     * the host-run equivalent of every per-game {@code <ns>:management/entities}
     * datapack function.
     */
    public int salvageAll() {
        int n = 0;
        for (GameSession s : sessions.values()) {
            if (!s.isActive()) continue;
            if (s.gameId < 0) continue;
            MinigameGame impl = games.get(s.game);
            if (impl == null) continue;
            for (ArcadePlayer ap : s.players.values()) {
                if (ap.gameId == s.gameId) continue;
                Player p = Bukkit.getPlayer(ap.uuid);
                if (p == null) continue;
                impl.onSalvage(s, this, p);
                n++;
            }
        }
        return n;
    }

    /**
     * Send a multi-line status dump of every session to {@code p}. Used by
     * {@code /arcade status} for host-side diagnostics.
     */
    public void dumpState(Player p) {
        if (p == null) return;
        for (GameSession s : sessions.values()) {
            String line = "<gray>" + s.game.namespace() + " <dark_gray>| "
                    + "<white>active=<aqua>" + s.isActive()
                    + " <dark_gray>| <white>cdOn=<aqua>" + s.cdOn
                    + " <dark_gray>| <white>cdTimer=<aqua>" + s.cdTimer
                    + " <dark_gray>| <white>clock=<aqua>" + s.clock
                    + " <dark_gray>| <white>players=<aqua>" + s.getPlayerCount()
                    + " <dark_gray>| <white>gameId=<aqua>" + s.gameId;
            p.sendMessage(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(line));
        }
    }

    /**
     * Convenience: all participants across every session, for salvage callers.
     */
    public Collection<ArcadePlayer> allParticipants() {
        return players.values();
    }
}
