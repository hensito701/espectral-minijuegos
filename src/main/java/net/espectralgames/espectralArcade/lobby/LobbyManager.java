package net.espectralgames.espectralArcade.lobby;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.game.MinigameGame;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.Region;
import net.espectralgames.espectralArcade.util.TagUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Lobby / hub driver. Mirrors the datapack {@code lobby:load} (gamerules),
 * {@code lobby:tick} (3 boxes), and the {@code lobby:common_join/leave} hooks.
 *
 * <p>Style mirror: UHC {@code FlowerPowerScen} — implements an interface,
 * extends {@code Listener}, lives in its own package, registers itself on
 * construction.
 */
public final class LobbyManager implements MinigameGame {

    private static final LobbyManager INSTANCE = new LobbyManager();

    /** Re-apply saturation / weakness every 100 ticks (5 s) per the datapack. */
    private static final int REAPPLY_INTERVAL_TICKS = 100;

    /** Hub spawn location (overrides {@code lobby.anti_cheat_tp} for void TP). */
    public static final Location HUB_SPAWN = new Location(
            Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0),
            0.5, 100.0, 0.5);

    private LobbyManager() {}

    public static LobbyManager getInstance() {
        return INSTANCE;
    }

    @Override
    public ArcadeGame game() {
        return ArcadeGame.LOBBY;
    }

    // ---------------------------------------------------------------
    //  Lifecycle hooks — all no-ops except `tick`
    // ---------------------------------------------------------------

    @Override
    public void onStart(GameSession session, ArcadeManager mgr) {
        // Lobby is always on; no start hook.
    }

    /**
     * Per-tick lobby enforcement.
     * <ol>
     *   <li>Force {@code adventure} on survival players in the hub box (admins bypass).</li>
     *   <li>Every 100 ticks, re-apply {@code weakness 5 10s} and {@code saturation 100 10s}.</li>
     *   <li>TP players in the void-floor box to {@link #HUB_SPAWN}.</li>
     *   <li>TP players in the void-ceiling box to {@link #HUB_SPAWN}.</li>
     *   <li>TP players in the anti-cheat ceiling box to {@code lobby.anti_cheat_tp}.</li>
     * </ol>
     */
    @Override
    @SuppressWarnings("unchecked")
    public void tick(GameSession session, ArcadeManager mgr) {
        EspectralArcade plugin = mgr.plugin;
        if (plugin == null) return;
        World world = Bukkit.getWorld(plugin.getArcadeConfig().worldName());
        if (world == null) return;

        Region hubBox        = plugin.getArenasConfig().lobbyHubBox();
        Region voidFloor     = plugin.getArenasConfig().lobbyVoidFloor();
        Region voidCeiling   = plugin.getArenasConfig().lobbyVoidCeiling();
        Region antiCheatCeil = plugin.getArenasConfig().lobbyAntiCheatCeiling();
        Location antiCheatTp = plugin.getArenasConfig().lobbyAntiCheatTp();

        Location hubSpawn = HUB_SPAWN.getWorld() != null
                ? HUB_SPAWN
                : new Location(world, 0.5, 100.0, 0.5);

        long tick = world.getFullTime();

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (TagUtils.hasAdmin(p)) continue;
            Location loc = p.getLocation();
            if (loc.getWorld() == null || !loc.getWorld().equals(world)) continue;

            if (antiCheatCeil.contains(loc) && antiCheatTp != null) {
                p.teleportAsync(antiCheatTp);
                continue;
            }
            if (voidFloor.contains(loc) || voidCeiling.contains(loc)) {
                p.teleportAsync(hubSpawn);
                continue;
            }

            if (hubBox.contains(loc)) {
                if (p.getGameMode() == GameMode.SURVIVAL) {
                    p.setGameMode(GameMode.ADVENTURE);
                }
                if (tick % REAPPLY_INTERVAL_TICKS == 0) {
                    p.addPotionEffect(new PotionEffect(
                            PotionEffectType.WEAKNESS, 200, 4, true, false, true));
                    p.addPotionEffect(new PotionEffect(
                            PotionEffectType.SATURATION, 200, 99, true, false, true));
                }
            }
        }
    }

    @Override
    public void onEnd(GameSession session, ArcadeManager mgr) {
        // Lobby never ends.
    }

    @Override
    public void onPlayerJoin(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        ArcadePlayer ap = mgr.player(player.getUniqueId());
        if (ap != null) {
            ap.reset();
        }
        TagUtils.removeAll(player, List.of(
                PlayerTag.ANVILSTORM, PlayerTag.SPLEEF, PlayerTag.SUMO, PlayerTag.TNTRUN,
                PlayerTag.CHHUNT, PlayerTag.CH_CHICKEN, PlayerTag.CH_HUNTER,
                PlayerTag.EFIFA, PlayerTag.EF_RED, PlayerTag.EF_BLUE, PlayerTag.EF_WAITING));
        player.sendActionBar(Component.empty());
    }

    @Override
    public void onPlayerLeave(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        net.espectralgames.espectralArcade.util.TeamUtils.clearPlayerTeams(player);
        // Match datapack's "wither.shoot @s" cue.
        player.playSound(player.getLocation(),
                "entity.wither.shoot",
                org.bukkit.SoundCategory.MASTER, 1.0f, 1.0f);
    }

    @Override
    public void onCountdownEnd(GameSession session, ArcadeManager mgr) {
        // No countdown in lobby.
    }

    @Override
    public void onSalvage(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        net.espectralgames.espectralArcade.util.TeamUtils.clearPlayerTeams(player);
        player.getActivePotionEffects().forEach(e -> player.removePotionEffect(e.getType()));
        player.getInventory().clear();
        // PDC reset
        player.getPersistentDataContainer().remove(
                new org.bukkit.NamespacedKey(EspectralArcade.getPlugin(), "gameId"));
    }

    @Override
    public Collection<ArcadePlayer> participants(GameSession session) {
        return Collections.emptyList();
    }

    // ---------------------------------------------------------------
    //  Gamerule bootstrap (verbatim from datapack `lobby:load`)
    // ---------------------------------------------------------------

    /**
     * Apply the 25 lobby gamerules listed in {@code docs/PLAN_v1.0.0.md} §4.1.
     */
    public static void applyGamerules(World w) {
        if (w == null) return;
        w.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        w.setGameRule(GameRule.COMMAND_BLOCK_OUTPUT, false);
        w.setGameRule(GameRule.DISABLE_RAIDS, true);
        w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        w.setGameRule(GameRule.DO_ENTITY_DROPS, false);
        w.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);
        w.setGameRule(GameRule.DO_INSOMNIA, false);
        w.setGameRule(GameRule.DO_MOB_LOOT, false);
        w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        w.setGameRule(GameRule.DO_PATROL_SPAWNING, false);
        w.setGameRule(GameRule.DO_TILE_DROPS, false);
        w.setGameRule(GameRule.DO_TRADER_SPAWNING, false);
        w.setGameRule(GameRule.DO_VINES_SPREAD, false);
        w.setGameRule(GameRule.DO_WARDEN_SPAWNING, false);
        w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        w.setGameRule(GameRule.FALL_DAMAGE, false);
        w.setGameRule(GameRule.KEEP_INVENTORY, true);
        w.setGameRule(GameRule.LOCATOR_BAR, false);
        w.setGameRule(GameRule.MOB_GRIEFING, false);
        w.setGameRule(GameRule.NATURAL_REGENERATION, false);
        w.setGameRule(GameRule.SHOW_DEATH_MESSAGES, false);
        // Time + weather (not GameRule enum entries in 1.21):
        w.setTime(6000L);
        w.setStorm(false);
        w.setWeatherDuration(0);
    }
}