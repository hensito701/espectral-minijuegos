package net.espectralgames.espectralArcade.config;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.util.Region;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Loads {@code arenas.yml} and exposes the coordinate defaults documented in
 * {@code docs/PLAN_v1.0.0.md} §3. All getters are non-null — missing keys
 * log a warning and return a sensible default.
 */
public class ArenasConfig {

    private final YamlConfiguration config;

    public ArenasConfig(File file) {
        if (!file.exists()) {
            if (file.getParentFile().mkdirs()) {
                EspectralArcade.LOGGER.info("arenas.yml directory created");
            }
        }
        this.config = YamlConfiguration.loadConfiguration(file);
    }

    public void reload(File file) {
        this.config.loadConfiguration(file);
    }

    private ConfigurationSection section(String path) {
        return config.getConfigurationSection(path);
    }

    private Region regionFrom(String path) {
        ConfigurationSection sec = section(path);
        if (sec == null) {
            EspectralArcade.LOGGER.warn("arenas.yml: missing section '{}', returning empty region", path);
            return Region.of(0, 0, 0, 0, 0, 0, defaultWorld());
        }
        List<Integer> min = readInts(sec, "min", List.of(0, 0, 0));
        List<Integer> size = readInts(sec, "size", List.of(0, 0, 0));
        return Region.of(min.get(0), min.get(1), min.get(2),
                size.get(0), size.get(1), size.get(2), defaultWorld());
    }

    private Location locationFrom(String path, double fallbackY) {
        List<Double> raw = readDoubles(section(path), null, List.of(0.0, fallbackY, 0.0));
        World w = Bukkit.getWorld(defaultWorld());
        return new Location(w, raw.get(0), raw.get(1), raw.get(2));
    }

    private List<Integer> readInts(ConfigurationSection sec, String key, List<Integer> fallback) {
        if (sec == null) return fallback;
        Object o = sec.get(key);
        if (o instanceof List<?> list) {
            List<Integer> out = new ArrayList<>(list.size());
            for (Object v : list) {
                if (v instanceof Number n) out.add(n.intValue());
                else if (v != null) {
                    try { out.add(Integer.parseInt(v.toString())); }
                    catch (NumberFormatException ignored) { out.add(0); }
                } else out.add(0);
            }
            return out;
        }
        return fallback;
    }

    private List<Double> readDoubles(ConfigurationSection sec, String key, List<Double> fallback) {
        if (sec == null || key == null) return fallback;
        Object o = sec.get(key);
        if (o instanceof List<?> list) {
            List<Double> out = new ArrayList<>(list.size());
            for (Object v : list) {
                if (v instanceof Number n) out.add(n.doubleValue());
                else if (v != null) {
                    try { out.add(Double.parseDouble(v.toString())); }
                    catch (NumberFormatException ignored) { out.add(0.0); }
                } else out.add(0.0);
            }
            return out;
        }
        return fallback;
    }

    private String defaultWorld() {
        return EspectralArcade.getPlugin().getArcadeConfig().worldName();
    }

    // -----------------------------------------------------------------
    //  Lobby
    // -----------------------------------------------------------------

    public Region lobbyHubBox()              { return regionFrom("lobby.hub_box"); }
    public Region lobbyVoidFloor()           { return regionFrom("lobby.void_floor"); }
    public Region lobbyVoidCeiling()         { return regionFrom("lobby.void_ceiling"); }
    public Region lobbyAntiCheatCeiling()    { return regionFrom("lobby.anti_cheat_ceiling"); }
    public Location lobbyAntiCheatTp()       { return locationFrom("lobby.anti_cheat_tp", 94.0); }

    // -----------------------------------------------------------------
    //  Anvilstorm
    // -----------------------------------------------------------------

    public Region anvilstormLobbyBox() {
        return regionFrom("anvilstorm.lobby_box");
    }

    public Region anvilstormFloorResetFrom() {
        ConfigurationSection sec = section("anvilstorm.floor_reset");
        return regionBetween(sec, "from", "to");
    }

    public Region anvilstormFloorResetTo() {
        // alias: "to" coords, with from-size as the size delta.
        ConfigurationSection sec = section("anvilstorm.floor_reset");
        return regionBetween(sec, "from", "to");
    }

    public Location anvilstormAnvilSpawn()   { return locationFrom("anvilstorm.anvil_spawn", 93.0); }
    public Location anvilstormWinTp()        { return locationFrom("anvilstorm.win_tp", 87.0); }

    // -----------------------------------------------------------------
    //  Spleef
    // -----------------------------------------------------------------

    public Region spleefLobbyBox()           { return regionFrom("spleef.lobby_box"); }
    public Region spleefVoidBox()            { return regionFrom("spleef.void_box"); }
    public Region spleefFloorSourceFrom()   { return regionBetween(section("spleef.floor_source"), "from", "to"); }
    public Region spleefFloorSourceTo()     { return regionBetween(section("spleef.floor_source"), "from", "to"); }
    public List<Location> spleefFloorDests() {
        List<Location> out = new ArrayList<>(3);
        List<Double> raw = readDoubles(section("spleef.floor_dest"), null, List.of());
        for (int i = 0; i + 2 < raw.size(); i += 3) {
            out.add(new Location(Bukkit.getWorld(defaultWorld()), raw.get(i), raw.get(i + 1), raw.get(i + 2)));
        }
        if (out.isEmpty()) {
            EspectralArcade.LOGGER.warn("arenas.yml: spleef.floor_dest missing; using 3 default y levels");
            World w = Bukkit.getWorld(defaultWorld());
            out.add(new Location(w, -23, 99, -98));
            out.add(new Location(w, -23, 93, -98));
            out.add(new Location(w, -23, 87, -98));
        }
        return out;
    }

    // -----------------------------------------------------------------
    //  Sumo
    // -----------------------------------------------------------------

    public Region sumoLobbyBox()            { return regionFrom("sumo.lobby_box"); }
    public Region sumoVoidBox()             { return regionFrom("sumo.void_box"); }
    public Region sumoFloorSourceFrom()     { return regionBetween(section("sumo.floor_source"), "from", "to"); }
    public Region sumoFloorSourceTo()       { return regionBetween(section("sumo.floor_source"), "from", "to"); }
    public Location sumoWinTp()             { return locationFrom("sumo.win_tp", 91.0); }

    // -----------------------------------------------------------------
    //  TNT Run
    // -----------------------------------------------------------------

    public Region tntrunLobbyBox()          { return regionFrom("tntrun.lobby_box"); }
    public Region tntrunVoidBox()           { return regionFrom("tntrun.void_box"); }
    public Region tntrunFloorSourceFrom()   { return regionBetween(section("tntrun.floor_source"), "from", "to"); }
    public Region tntrunFloorSourceTo()     { return regionBetween(section("tntrun.floor_source"), "from", "to"); }
    public List<Location> tntrunFloorDests() {
        List<Location> out = new ArrayList<>(2);
        List<Double> raw = readDoubles(section("tntrun.floor_dest"), null, List.of());
        for (int i = 0; i + 2 < raw.size(); i += 3) {
            out.add(new Location(Bukkit.getWorld(defaultWorld()), raw.get(i), raw.get(i + 1), raw.get(i + 2)));
        }
        if (out.isEmpty()) {
            EspectralArcade.LOGGER.warn("arenas.yml: tntrun.floor_dest missing; using 2 default y levels");
            World w = Bukkit.getWorld(defaultWorld());
            out.add(new Location(w, 77, 99, -98));
            out.add(new Location(w, 77, 87, -98));
        }
        return out;
    }

    // -----------------------------------------------------------------
    //  Chicken Hunt
    // -----------------------------------------------------------------

    public Region chhuntLobbyBox()          { return regionFrom("chhunt.lobby_box"); }
    public Location chhuntChickenSpawn()    { return locationFrom("chhunt.chicken_spawn", 100.0); }
    public int chhuntMaxPlayers() {
        return section("chhunt") != null
                ? section("chhunt").getInt("max_players", 16)
                : 16;
    }

    /**
     * Per-total-player health table. Maps "1".."16" to the chicken's {@code max_health}
     * for that player count. Defaults to UHC-style values from PLAN §4.6.
     */
    public int chhuntHealthFor(int totalPlayers) {
        int idx = Math.max(1, Math.min(16, totalPlayers));
        ConfigurationSection sec = section("chhunt.health_table");
        if (sec != null) {
            return sec.getInt(String.valueOf(idx), defaultChhuntHealth(idx));
        }
        return defaultChhuntHealth(idx);
    }

    private static int defaultChhuntHealth(int idx) {
        int[] table = { 18, 18, 18, 26, 34, 42, 22, 27, 32, 36, 24, 27, 30, 33, 25, 27 };
        return table[idx - 1];
    }

    // -----------------------------------------------------------------
    //  eFIFA
    // -----------------------------------------------------------------

    public Region efifaLobbyBox()           { return regionFrom("efifa.lobby_box"); }
    public Region efifaPitch()              { return regionFrom("efifa.pitch"); }
    public Location efifaBallSpawn()        { return locationFrom("efifa.ball_spawn", 100.0); }
    public Location efifaRedGoal()          { return locationFrom("efifa.red_goal", 99.0); }
    public Location efifaBlueGoal()         { return locationFrom("efifa.blue_goal", 99.0); }
    public int efifaMatchDurationTicks() {
        return section("efifa") != null
                ? section("efifa").getInt("match_duration_ticks", 6000)
                : 6000;
    }

    /**
     * Returns the z-range {@code [min, max]} for the kickoff barriers (default 55..95).
     */
    public int[] efifaKickoffBarrierZRange() {
        List<Double> raw = readDoubles(section("efifa"), "kickoff_barrier_z_range", List.of(55.0, 95.0));
        if (raw.size() < 2) return new int[]{55, 95};
        return new int[]{raw.get(0).intValue(), raw.get(1).intValue()};
    }

    public Location efifaRedKickoffSpread() {
        List<Double> raw = readDoubles(section("efifa"), "red_kickoff_spread", List.of(18.0, 75.0));
        return new Location(Bukkit.getWorld(defaultWorld()), raw.get(0), 0, raw.get(1));
    }

    public Location efifaBlueKickoffSpread() {
        List<Double> raw = readDoubles(section("efifa"), "blue_kickoff_spread", List.of(-18.0, 75.0));
        return new Location(Bukkit.getWorld(defaultWorld()), raw.get(0), 0, raw.get(1));
    }

    // -----------------------------------------------------------------
    //  helpers
    // -----------------------------------------------------------------

    private Region regionBetween(ConfigurationSection sec, String fromKey, String toKey) {
        if (sec == null) {
            EspectralArcade.LOGGER.warn("arenas.yml: missing section for '{}/{}'", fromKey, toKey);
            return Region.of(0, 0, 0, 0, 0, 0, defaultWorld());
        }
        List<Integer> a = readInts(sec, fromKey, List.of(0, 0, 0));
        List<Integer> b = readInts(sec, toKey,   List.of(0, 0, 0));
        int sizeX = Math.abs(b.get(0) - a.get(0));
        int sizeY = Math.abs(b.get(1) - a.get(1));
        int sizeZ = Math.abs(b.get(2) - a.get(2));
        return Region.of(Math.min(a.get(0), b.get(0)),
                Math.min(a.get(1), b.get(1)),
                Math.min(a.get(2), b.get(2)),
                sizeX, sizeY, sizeZ, defaultWorld());
    }

    @SuppressWarnings("unused")
    private Map<String, Object> dump() {
        return config.getValues(true);
    }
}
