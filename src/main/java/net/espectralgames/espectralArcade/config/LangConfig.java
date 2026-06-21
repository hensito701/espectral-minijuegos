package net.espectralgames.espectralArcade.config;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.Collections;
import java.util.List;

/**
 * Wrapper around the plugin's {@code lang.yml}. Mirrors UHC's
 * {@code LangConfig} but rooted at {@code arcade.} instead of {@code uhc.}
 *
 * <p>All getters are null-safe — a missing key returns the raw key string so
 * broken translations are still visible in-game rather than silently empty.
 */
public class LangConfig {

    private YamlConfiguration config;

    public LangConfig(EspectralArcade plugin, File file) {
        if (!file.exists()) {
            if (file.getParentFile().mkdirs()) {
                EspectralArcade.LOGGER.info("lang.yml directory created");
            }
            plugin.saveResource("lang.yml", false);
        }
        this.reload(file);
    }

    /**
     * @return localized string for {@code arcade.<ns>.<key>}, or {@code arcade.<ns>.<key>}
     *         if no translation exists (so devs see broken keys at runtime).
     */
    public String game(@NotNull ArcadeGame g, @NotNull String key) {
        return get("arcade." + g.namespace() + "." + key);
    }

    /**
     * Null-safe raw key lookup.
     */
    public String get(@NotNull String key) {
        return this.config != null && this.config.contains(key)
                ? this.config.getString(key, key)
                : key;
    }

    /**
     * Null-safe list lookup; returns an empty list when missing.
     */
    public List<String> getList(@NotNull String key) {
        if (this.config == null || !this.config.contains(key)) return Collections.emptyList();
        List<String> out = this.config.getStringList(key);
        return out == null ? Collections.emptyList() : out;
    }

    public boolean has(@NotNull String key) {
        return this.config != null && this.config.contains(key);
    }

    public void reload(File file) {
        this.config = YamlConfiguration.loadConfiguration(file);
    }
}
