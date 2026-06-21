package net.espectralgames.espectralArcade.tntrun;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.game.MinigameGame;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.espectralgames.espectralArcade.util.BlockCopy;
import net.espectralgames.espectralArcade.util.Region;
import net.espectralgames.espectralArcade.util.SoundUtils;
import net.espectralgames.espectralArcade.util.Spreadplayers;
import net.espectralgames.espectralArcade.util.TeamUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * TNT-Run state machine — mirrors {@code tntrun:tick} (PLAN §4.5).
 *
 * <p>Lifecycle:
 * <ol>
 *   <li>{@link #onStart} — clone 2 floor destinations, kit + effects, schedule 5→0 countdown.</li>
 *   <li>{@link #tick} — apply {@code Mechero MK 2} flints every tick, run
 *       {@link TntrunTntCleanup#removeStaleTnt} after clock &gt;= 10, floor team logic
 *       at clock 88..100, void death, win check.</li>
 *   <li>{@link #onEnd} — clear, TP to lobby, reset session.</li>
 * </ol>
 */
public final class TntrunGame implements MinigameGame, Listener {

    private static final int[] COUNTDOWN_STEPS = {5, 4, 3, 2, 1, 0};
    private static final int PRE_GAME_COUNTDOWN_TICKS = 400;
    private static final int WIN_GRACE_TICKS = 20;
    private static final int TNT_CLEANUP_START_CLOCK = 10;
    private static final int FLOOR_DISSOLVE_START = 88;
    private static final int FLOOR_DISSOLVE_END = 100;

    /** Hotbar slot for the "Mechero MK 2" flint_and_steel. */
    private static final int MECHERO_SLOT = 0;

    private static final String MECHERO_NAME = "Mechero MK 2";

    public TntrunGame() {}

    @Override
    public ArcadeGame game() { return ArcadeGame.TNTRUN; }

    // ---------------------------------------------------------------
    //  onStart
    // ---------------------------------------------------------------

    @Override
    public void onStart(GameSession session, ArcadeManager mgr) {
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());
        if (world == null) return;

        session.gameId = ThreadLocalRandom.current().nextInt(1, 100_000_000);

        // Clone 2 floor destinations.
        Region src = plugin.getArenasConfig().tntrunFloorSourceFrom();
        List<Location> dests = plugin.getArenasConfig().tntrunFloorDests();
        if (src != null && dests != null) {
            for (int i = 0; i < dests.size(); i++) {
                try {
                    BlockCopy.clone(world,
                            new Location(world, src.minX, src.minY, src.minZ),
                            src.maxX() - src.minX + 1,
                            src.maxY() - src.minY + 1,
                            src.maxZ() - src.minZ + 1,
                            dests.get(i));
                } catch (Exception ex) {
                    EspectralArcade.LOGGER.warn("Tntrun floor {} clone failed: {}",
                            i, ex.getMessage());
                }
            }
        }

        List<Player> tagged = new ArrayList<>();
        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) tagged.add(p);
        }
        Spreadplayers.spread(world, tagged, 100.0, -75.0, 2.0, 8.0, true);
        applyKit(tagged);

        session.cdOn = true;
        session.cdTimer = PRE_GAME_COUNTDOWN_TICKS;
        session.clockOn = true;
        scheduleCountdown(session, mgr);

        EspectralArcade.LOGGER.info("Tntrun started: gameId={}, participants={}",
                session.gameId, tagged.size());
    }

    private void scheduleCountdown(GameSession session, ArcadeManager mgr) {
        int stepInterval = Math.max(1, PRE_GAME_COUNTDOWN_TICKS / COUNTDOWN_STEPS.length);
        for (int i = 0; i < COUNTDOWN_STEPS.length; i++) {
            final int number = COUNTDOWN_STEPS[i];
            BukkitTask t = Bukkit.getScheduler().runTaskLater(mgr.plugin, () -> {
                if (!session.cdOn) return;
                announceCountdown(session, number);
                if (number == 0) {
                    session.cdOn = false;
                    session.gameOn = true;
                    session.clock = 0;
                    onCountdownEnd(session, mgr);
                }
            }, (long) stepInterval * (i + 1));
            session.addScheduled(t);
        }
    }

    private void announceCountdown(GameSession session, int number) {
        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) continue;
            String text = number == 0
                    ? "<b><dark_gray>[<red>TNT Run<dark_gray>]</b> <green>¡YA!"
                    : "<b><dark_gray>[<red>TNT Run<dark_gray>]</b> <aqua>" + number;
            p.sendActionBar(MiniMessageBuilder.minimessage(text));
            SoundUtils.play(p, "block.note_block.pling", 1.0f, 1.0f);
        }
    }

    // ---------------------------------------------------------------
    //  tick
    // ---------------------------------------------------------------

    @Override
    public void tick(GameSession session, ArcadeManager mgr) {
        if (!session.gameOn) return;
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());
        if (world == null) return;

        ItemStack mechero = buildMechero();

        Region voidBox = plugin.getArenasConfig().tntrunVoidBox();

        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) continue;

            // 1. Mechero MK 2 every tick.
            p.getInventory().setItem(MECHERO_SLOT, mechero);

            // 2. Floor-team assignment at clock 88..100.
            if (session.clock >= FLOOR_DISSOLVE_START && session.clock <= FLOOR_DISSOLVE_END) {
                int y = p.getLocation().getBlockY();
                if (y >= 90) {
                    TeamUtils.join(p, "tntrun2");
                } else {
                    TeamUtils.join(p, "tntrun1");
                }
            }

            // 3. Void death.
            if (voidBox != null && voidBox.contains(p.getLocation())) {
                onPlayerLeave(session, mgr, p);
            }
        }

        // 4. TNT cleanup (after clock >= 10).
        if (session.clock >= TNT_CLEANUP_START_CLOCK) {
            TntrunTntCleanup.removeStaleTnt(session, mgr);
        }

        // 5. Win check.
        if (session.clock >= WIN_GRACE_TICKS && session.getPlayerCount() <= 1) {
            onEnd(session, mgr);
        }
    }

    /**
     * Build the {@code Mechero MK 2} flint_and_steel: unbreakable + display name.
     * Used to remove nearby TNT (the datapack effect — round 3 wires the listener).
     */
    static ItemStack buildMechero() {
        ItemStack flint = new ItemStack(Material.FLINT_AND_STEEL);
        ItemMeta meta = flint.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(MECHERO_NAME);
            meta.setUnbreakable(true);
            try {
                meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
            } catch (NoSuchFieldError ignored) {
                // legacy API
            }
            flint.setItemMeta(meta);
        }
        return flint;
    }

    // ---------------------------------------------------------------
    //  onEnd
    // ---------------------------------------------------------------

    @Override
    public void onEnd(GameSession session, ArcadeManager mgr) {
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());

        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) continue;
            p.getInventory().clear();
            p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
            TeamUtils.leave(p, "tntrun1");
            TeamUtils.leave(p, "tntrun2");
            p.removeScoreboardTag(PlayerTag.TNTRUN.tag());
            if (world != null) {
                Region lobbyBox = plugin.getArenasConfig().tntrunLobbyBox();
                if (lobbyBox != null) {
                    Location spawn = lobbyBox.center(lobbyBox.worldName);
                    if (spawn != null) p.teleportAsync(spawn);
                }
            }
        }

        if (session.getPlayerCount() == 1) {
            UUID winnerId = session.players.keySet().iterator().next();
            Player winner = Bukkit.getPlayer(winnerId);
            if (winner != null && winner.isOnline()) {
                String raw = mgr.lang.game(game(), "victory").replace("%user%", winner.getName());
                winner.sendMessage(MiniMessageBuilder.minimessage(
                        "<b><dark_gray>[<red>TNT Run<dark_gray>]</b> <green>" + raw));
            }
        }

        if (session.tntrunFuseTimes != null) session.tntrunFuseTimes.clear();
        session.cancelTasks();
        session.reset();
        HandlerList.unregisterAll(this);
        EspectralArcade.LOGGER.info("Tntrun ended: gameId={}", session.gameId);
    }

    // ---------------------------------------------------------------
    //  Player join / leave
    // ---------------------------------------------------------------

    @Override
    public void onPlayerJoin(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        player.addScoreboardTag(PlayerTag.TNTRUN.tag());
        TeamUtils.join(player, "tntrun1");
        ArcadePlayer ap = mgr.player(player.getUniqueId());
        if (ap != null) {
            ap.addTag(PlayerTag.TNTRUN);
            ap.gameId = session.gameId;
        }
        SoundUtils.play(player, "block.note_block.pling", 1.0f, 1.2f);
    }

    @Override
    public void onPlayerLeave(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        TeamUtils.leave(player, "tntrun1");
        TeamUtils.leave(player, "tntrun2");
        player.removeScoreboardTag(PlayerTag.TNTRUN.tag());
        ArcadePlayer ap = mgr.player(player.getUniqueId());
        if (ap != null) ap.removeTag(PlayerTag.TNTRUN);
        player.getInventory().clear();
        player.getActivePotionEffects().forEach(e -> player.removePotionEffect(e.getType()));
        session.players.remove(player.getUniqueId());
    }

    // ---------------------------------------------------------------
    //  Countdown end / salvage
    // ---------------------------------------------------------------

    @Override
    public void onCountdownEnd(GameSession session, ArcadeManager mgr) {
        session.cdOn = false;
        session.gameOn = true;
        session.clockOn = true;
        session.clock = 0;
    }

    @Override
    public void onSalvage(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        ArcadePlayer ap = mgr.player(player.getUniqueId());
        if (ap != null && ap.gameId == session.gameId) return;
        TeamUtils.leave(player, "tntrun1");
        TeamUtils.leave(player, "tntrun2");
        player.removeScoreboardTag(PlayerTag.TNTRUN.tag());
        player.getInventory().clear();
        player.getActivePotionEffects().forEach(e -> player.removePotionEffect(e.getType()));
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());
        if (world != null) player.teleportAsync(new Location(world, 0.5, 100.0, 0.5));
        if (ap != null) {
            ap.removeTag(PlayerTag.TNTRUN);
            ap.gameId = session.gameId;
        }
    }

    @Override
    public Collection<ArcadePlayer> participants(GameSession session) {
        return session.players.values();
    }

    // ---------------------------------------------------------------
    //  Kit
    // ---------------------------------------------------------------

    private static void applyKit(Collection<Player> players) {
        for (Player p : players) {
            if (p == null || !p.isOnline()) continue;
            p.getInventory().clear();
            // PLAN §6.1 tntrun effects = anvilstorm kit.
            p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION,
                    Integer.MAX_VALUE, 0, true, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION,
                    Integer.MAX_VALUE, 9, true, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,
                    Integer.MAX_VALUE, 9, true, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS,
                    Integer.MAX_VALUE, 49, true, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_HEALTH,
                    200, 9, true, false, true));
            p.getInventory().setItem(MECHERO_SLOT, buildMechero());
        }
    }
}