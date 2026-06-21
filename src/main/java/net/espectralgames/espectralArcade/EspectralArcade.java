package net.espectralgames.espectralArcade;

import net.espectralgames.espectralArcade.config.ArenasConfig;
import net.espectralgames.espectralArcade.config.ArcadeConfig;
import net.espectralgames.espectralArcade.config.LangConfig;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameRegistry;
import org.bukkit.plugin.java.JavaPlugin;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;

/**
 * Espectral Arcade v1.0.0 — main class.
 *
 * <p>Phase 1 (round 1) wires the foundation: file bootstrapping, configuration
 * loaders, manager initialisation, and the central {@link ArcadeManager}. Round 2
 * (game-specific packages) adds the actual game state machines.
 *
 * <p>See {@code docs/PLAN_v1.0.0.md} for the full datapack-to-plugin mapping.
 */
public final class EspectralArcade extends JavaPlugin {

    private static EspectralArcade plugin;
    public static final Logger LOGGER = LoggerFactory.getLogger("Arcade");

    private File langFile;
    private File arenasFile;
    private File configFile;
    private LangConfig langConfig;
    private ArenasConfig arenasConfig;
    private ArcadeConfig arcadeConfig;
    private ArcadeManager manager;

    @Override
    public void onEnable() {
        plugin = this;
        createFiles();
        this.manager = new ArcadeManager();
        this.manager.init(this);
        GameRegistry.init();

        // Round 3 wiring: register the central listener stack + Brigadier command.
        getServer().getPluginManager().registerEvents(new EventBus(), this);
        getServer().getPluginManager().registerEvents(
                new net.espectralgames.espectralArcade.game.sign.ArcadeSignListener(), this);
        getServer().getPluginManager().registerEvents(
                new net.espectralgames.espectralArcade.event.AnvilDamageListener(), this);
        getServer().getPluginManager().registerEvents(
                new net.espectralgames.espectralArcade.event.SignDeathListener(), this);

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, c ->
                c.registrar().register(
                        new net.espectralgames.espectralArcade.command.ArcadeCommand().build(),
                        "Espectral Arcade top-level"));

        LOGGER.info("EspectralArcade v{} enabled (round 3 wiring: command + sign + event-bus + manager).",
                getDescription().getVersion());
    }

    @Override
    public void onDisable() {
        if (this.manager != null) this.manager.shutdown();
        net.espectralgames.espectralArcade.lobby.LobbyBookBuilder.clearCache();
        LOGGER.info("EspectralArcade disabled.");
    }

    public static EspectralArcade getPlugin() {
        return plugin;
    }

    // ---------------------------------------------------------------
    //  File bootstrap (mirrors EspectralUHC.createFiles pattern)
    // ---------------------------------------------------------------

    private void createFiles() {
        if (!getDataFolder().exists() && getDataFolder().mkdirs()) {
            LOGGER.info("Plugin folder created");
        }

        this.langFile   = new File(getDataFolder(), "lang.yml");
        this.arenasFile = new File(getDataFolder(), "arenas.yml");
        this.configFile = new File(getDataFolder(), "config.yml");

        if (!this.langFile.exists()) {
            saveResource("lang.yml", false);
        }
        if (!this.arenasFile.exists()) {
            saveResource("arenas.yml", false);
        }
        if (!this.configFile.exists()) {
            saveResource("config.yml", false);
        }

        this.langConfig   = new LangConfig(this, langFile);
        this.arenasConfig = new ArenasConfig(arenasFile);
        this.arcadeConfig = new ArcadeConfig(configFile);

        LOGGER.info("lang.yml, arenas.yml and config.yml loaded");
    }

    // ---------------------------------------------------------------
    //  Getters (foundation round 1 surface)
    // ---------------------------------------------------------------

    public LangConfig getLangConfig() {
        return langConfig;
    }

    public ArenasConfig getArenasConfig() {
        return arenasConfig;
    }

    public ArcadeConfig getArcadeConfig() {
        return arcadeConfig;
    }

    public ArcadeManager getManager() {
        return manager;
    }

    public File getLangFile()   { return langFile; }
    public File getArenasFile() { return arenasFile; }
    public File getConfigFile() { return configFile; }

    /**
     * Round-3 wiring: game classes call this from their constructor. We forward
     * to the manager if {@code game} is a {@link net.espectralgames.espectralArcade.game.MinigameGame},
     * otherwise log a warning. The round-1 stub has been retired.
     */
    public void registerGame(Object game) {
        if (manager == null) return;
        if (game instanceof net.espectralgames.espectralArcade.game.MinigameGame mg) {
            manager.registerGame(mg);
        } else {
            LOGGER.warn("registerGame: ignoring non-MinigameGame {}", game);
        }
    }

    /**
     * Round-2 hook: reloads lang + arenas + config in place.
     */
    public void reloadConfigs() {
        if (langFile != null)   this.langConfig.reload(langFile);
        if (arenasFile != null) this.arenasConfig.reload(arenasFile);
        if (configFile != null) this.arcadeConfig = new ArcadeConfig(configFile);
        LOGGER.info("Arcade configs reloaded");
    }
}
