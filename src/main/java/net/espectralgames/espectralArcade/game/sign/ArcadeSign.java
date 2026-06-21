package net.espectralgames.espectralArcade.game.sign;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Persistent record of one in-world sign bound to a {@link ArcadeGame game}.
 * Stored both on the sign block (via PDC tags for fast runtime lookup) and
 * in {@code plugins/EspectralArcade/signs.yml} (for crash-safe reload).
 */
public final class ArcadeSign {

    public final Location location;
    public final ArcadeGame game;
    public final SignType type;

    public ArcadeSign(Location location, ArcadeGame game, SignType type) {
        this.location = location;
        this.game = game;
        this.type = type;
    }

    /**
     * Equality is positional + semantic: two signs at the same world/x/y/z
     * for the same game+type are the same sign.
     */
    public boolean matches(Location loc) {
        if (loc == null || location == null) return false;
        if (!Objects.equals(loc.getWorld(), location.getWorld())) return false;
        return loc.getBlockX() == location.getBlockX()
                && loc.getBlockY() == location.getBlockY()
                && loc.getBlockZ() == location.getBlockZ();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ArcadeSign other)) return false;
        return game == other.game
                && type == other.type
                && Objects.equals(location, other.location);
    }

    @Override
    public int hashCode() {
        return Objects.hash(location, game, type);
    }

    // ---------------------------------------------------------------
    //  YAML persistence
    // ---------------------------------------------------------------

    private static final String YAML_NAME = "signs.yml";

    /**
     * Read every sign from {@code plugins/EspectralArcade/signs.yml}. Missing
     * file or section yields an empty list — host has not bound any signs yet.
     */
    public static List<ArcadeSign> loadAll(EspectralArcade plugin) {
        List<ArcadeSign> out = new ArrayList<>();
        File file = new File(plugin.getDataFolder(), YAML_NAME);
        if (!file.exists()) return out;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("signs");
        if (root == null) return out;
        for (String key : root.getKeys(false)) {
            ConfigurationSection sec = root.getConfigurationSection(key);
            if (sec == null) continue;
            String worldName = sec.getString("world");
            if (worldName == null) continue;
            World w = Bukkit.getWorld(worldName);
            if (w == null) continue;
            int x = sec.getInt("x");
            int y = sec.getInt("y");
            int z = sec.getInt("z");
            ArcadeGame g = ArcadeGame.fromNamespace(sec.getString("game"));
            SignType t;
            try {
                t = SignType.valueOf(sec.getString("type", "JOIN"));
            } catch (IllegalArgumentException ex) {
                continue;
            }
            if (g == null) continue;
            out.add(new ArcadeSign(new Location(w, x, y, z), g, t));
        }
        return out;
    }

    /**
     * Append this sign to {@code signs.yml} so it survives a restart.
     */
    public void persist(EspectralArcade plugin) {
        File file = new File(plugin.getDataFolder(), YAML_NAME);
        YamlConfiguration yaml = new YamlConfiguration();
        if (file.exists()) yaml.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("signs");
        if (root == null) root = yaml.createSection("signs");
        String key = location.getWorld().getName() + ":" + location.getBlockX()
                + "," + location.getBlockY() + "," + location.getBlockZ();
        ConfigurationSection sec = root.createSection(key);
        sec.set("world", location.getWorld().getName());
        sec.set("x", location.getBlockX());
        sec.set("y", location.getBlockY());
        sec.set("z", location.getBlockZ());
        sec.set("game", game.namespace());
        sec.set("type", type.name());
        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save signs.yml: " + ex.getMessage());
        }
    }
}
