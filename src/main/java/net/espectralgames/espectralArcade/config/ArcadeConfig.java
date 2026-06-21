package net.espectralgames.espectralArcade.config;

import net.espectralgames.espectralArcade.EspectralArcade;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

/**
 * Wraps {@code config.yml} with safe defaults. All fields are read on construction;
 * missing keys fall back to the documented defaults so operators can ship a minimal
 * config file.
 */
public class ArcadeConfig {

    private final YamlConfiguration config;
    private final String worldName;
    private final boolean adminBypass;
    private final int bookCooldownSeconds;
    private final boolean keepLoadedChunks;
    private final boolean enableHubForcedGamemode;
    private final boolean enableEagerWorldLoad;

    public ArcadeConfig(File file) {
        if (!file.exists()) {
            if (file.getParentFile().mkdirs()) {
                EspectralArcade.LOGGER.info("config.yml directory created");
            }
            EspectralArcade.getPlugin().saveResource("config.yml", false);
        }
        this.config = YamlConfiguration.loadConfiguration(file);

        this.worldName = config.getString("worldName", "minijuegos");
        this.adminBypass = config.getBoolean("adminBypass", true);
        this.bookCooldownSeconds = config.getInt("bookCooldownSeconds", 6);
        this.keepLoadedChunks = config.getBoolean("keepLoadedChunks", true);
        this.enableHubForcedGamemode = config.getBoolean("enableHubForcedGamemode", true);
        this.enableEagerWorldLoad = config.getBoolean("enableEagerWorldLoad", true);

        EspectralArcade.LOGGER.info("config.yml loaded: world={}, adminBypass={}, bookCooldown={}s",
                worldName, adminBypass, bookCooldownSeconds);
    }

    public String worldName()                 { return worldName; }
    public boolean adminBypass()              { return adminBypass; }
    public int bookCooldownSeconds()          { return bookCooldownSeconds; }
    public boolean keepLoadedChunks()         { return keepLoadedChunks; }
    public boolean enableHubForcedGamemode()  { return enableHubForcedGamemode; }
    public boolean enableEagerWorldLoad()     { return enableEagerWorldLoad; }
}
