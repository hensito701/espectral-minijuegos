package net.espectralgames.espectralArcade;

import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Espectral Arcade v1.0.0-rc.0 — empty scaffold.
 *
 * <p>Phase 1 implementation lands in v1.0.0 (1:1 datapack port). This stub
 * is here so the build pipeline is wired and the plugin can boot without
 * errors while the manager/game classes are authored.
 *
 * <p>See {@code docs/PLAN_v1.0.0.md} for the full datapack-to-plugin
 * mapping.
 */
public final class EspectralArcade extends JavaPlugin {

    private static EspectralArcade plugin;
    public static final Logger LOGGER = LoggerFactory.getLogger("Arcade");

    @Override
    public void onEnable() {
        plugin = this;
        LOGGER.info("EspectralArcade v{} enabled (scaffold — no game logic yet).", getDescription().getVersion());
        LOGGER.info("See docs/PLAN_v1.0.0.md for the implementation roadmap.");
    }

    @Override
    public void onDisable() {
        LOGGER.info("EspectralArcade disabled.");
    }

    public static EspectralArcade getPlugin() {
        return plugin;
    }
}
