package net.espectralgames.espectralArcade.spleef;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.game.MinigameGame;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.espectralgames.espectralArcade.util.Region;
import net.espectralgames.espectralArcade.util.SoundUtils;
import net.espectralgames.espectralArcade.util.Spreadplayers;
import net.espectralgames.espectralArcade.util.TeamUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Spleef state machine — mirrors {@code spleef:tick} (PLAN §4.3).
 *
 * <p>Lifecycle:
 * <ol>
 *   <li>{@link #onStart} — clone 3 floor destinations, kit + effects, schedule 5→0 countdown.</li>
 *   <li>{@link #tick} — kit re-application, floor-color teams, floor management at the
 *       documented clock thresholds, lobby-box item/arrow cleanup, void death, win check.</li>
 *   <li>{@link #onEnd} — clear inventory, TP to lobby, reset session.</li>
 * </ol>
 */
public final class SpleefGame implements MinigameGame, Listener {

    private static final int[] COUNTDOWN_STEPS = {5, 4, 3, 2, 1, 0};
    private static final int PRE_GAME_COUNTDOWN_TICKS = 400;
    private static final int WIN_GRACE_TICKS = 20;

    /** Slot index 0 — the diamond shovel "Quitanieves". */
    private static final int KIT_SLOT_SHOVEL = 0;

    public SpleefGame() {}

    @Override
    public ArcadeGame game() { return ArcadeGame.SPLEEF; }

    // ---------------------------------------------------------------
    //  onStart
    // ---------------------------------------------------------------

    @Override
    public void onStart(GameSession session, ArcadeManager mgr) {
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());
        if (world == null) return;

        session.gameId = ThreadLocalRandom.current().nextInt(1, 100_000_000);

        // Clone floors 1, 2, 3.
        SpleefFloors.floor1(world, plugin.getArenasConfig());
        SpleefFloors.floor2(world, plugin.getArenasConfig(), null);
        SpleefFloors.floor3(world, plugin.getArenasConfig(), null, null);

        List<Player> tagged = new ArrayList<>();
        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) tagged.add(p);
        }
        // Spreadparticipants into the arena.
        Spreadplayers.spread(world, tagged, -23.0, -75.0, 2.0, 8.0, true);
        applyKit(tagged);

        session.cdOn = true;
        session.cdTimer = PRE_GAME_COUNTDOWN_TICKS;
        session.clockOn = true;
        scheduleCountdown(session, mgr);

        EspectralArcade.LOGGER.info("Spleef started: gameId={}, participants={}",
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
                    ? "<b><dark_gray>[<aqua>Spleef<dark_gray>]</b> <green>¡YA!"
                    : "<b><dark_gray>[<aqua>Spleef<dark_gray>]</b> <aqua>" + number;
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

        Region voidBox = plugin.getArenasConfig().spleefVoidBox();
        Region lobbyBox = plugin.getArenasConfig().spleefLobbyBox();
        List<Player> alive = new ArrayList<>();

        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) continue;

            // Re-apply kit every tick (matches "items" tick step).
            p.getInventory().setItem(KIT_SLOT_SHOVEL, SpleefFloors.buildQuitanieves());

            // Floor-color team assignment.
            String team = SpleefFloors.teamForY(p.getLocation().getBlockY());
            TeamUtils.join(p, team);

            // Refill snowballs periodically — datapack gives 1 per 15 mined blocks.
            if (session.clock % 100 == 0) {
                int needed = 16 - countSnowballs(p);
                if (needed > 0) p.getInventory().addItem(new ItemStack(Material.SNOWBALL, needed));
            }

            if (voidBox != null && voidBox.contains(p.getLocation())) {
                onPlayerLeave(session, mgr, p);
                continue;
            }
            alive.add(p);
        }

        // Item + arrow cleanup in arena.
        if (lobbyBox != null) {
            for (Item it : world.getEntitiesByClass(Item.class)) {
                if (it == null || it.isDead()) continue;
                if (lobbyBox.contains(it.getLocation())) it.remove();
            }
            for (Arrow a : world.getEntitiesByClass(Arrow.class)) {
                if (a == null || a.isDead()) continue;
                if (lobbyBox.contains(a.getLocation())) a.remove();
            }
        }

        // Floor management per SpleefFloors thresholds.
        if (session.clock == SpleefFloors.floor1Clock()) {
            SpleefFloors.floor1(world, plugin.getArenasConfig()); // re-clone (no-op if already cloned)
            // Real melt is fill air; round 3's BlockBreakEvent will trigger it. Here we just warn.
            SpleefFloors.floor1Warning(world, alive);
        } else if (session.clock == SpleefFloors.floor2WarningClock()) {
            SpleefFloors.floor2Warning(world, alive);
        } else if (session.clock == SpleefFloors.floor2Clock()) {
            SpleefFloors.floor2(world, plugin.getArenasConfig(), alive);
        } else if (session.clock == SpleefFloors.floor3WarningClock()) {
            SpleefFloors.floor3Warning(world, alive);
        } else if (session.clock == SpleefFloors.floor3Clock()) {
            SpleefFloors.floor3(world, plugin.getArenasConfig(), alive, session);
        }

        // Win check.
        if (session.clock >= WIN_GRACE_TICKS && session.getPlayerCount() <= 1) {
            onEnd(session, mgr);
        }
    }

    private static int countSnowballs(Player p) {
        int total = 0;
        for (ItemStack is : p.getInventory().getContents()) {
            if (is != null && is.getType() == Material.SNOWBALL) total += is.getAmount();
        }
        return total;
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
            TeamUtils.leave(p, "spleef1");
            TeamUtils.leave(p, "spleef2");
            TeamUtils.leave(p, "spleef3");
            p.removeScoreboardTag(PlayerTag.SPLEEF.tag());
            if (world != null) {
                Region lobbyBox = plugin.getArenasConfig().spleefLobbyBox();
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
                        "<b><dark_gray>[<aqua>Spleef<dark_gray>]</b> <green>" + raw));
            }
        }

        session.cancelTasks();
        session.reset();
        HandlerList.unregisterAll(this);
        EspectralArcade.LOGGER.info("Spleef ended: gameId={}", session.gameId);
    }

    // ---------------------------------------------------------------
    //  Player join / leave
    // ---------------------------------------------------------------

    @Override
    public void onPlayerJoin(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        player.addScoreboardTag(PlayerTag.SPLEEF.tag());
        TeamUtils.join(player, "spleef");
        ArcadePlayer ap = mgr.player(player.getUniqueId());
        if (ap != null) {
            ap.addTag(PlayerTag.SPLEEF);
            ap.gameId = session.gameId;
        }
        SoundUtils.play(player, "block.note_block.pling", 1.0f, 1.2f);
    }

    @Override
    public void onPlayerLeave(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        TeamUtils.leave(player, "spleef");
        TeamUtils.leave(player, "spleef1");
        TeamUtils.leave(player, "spleef2");
        TeamUtils.leave(player, "spleef3");
        player.removeScoreboardTag(PlayerTag.SPLEEF.tag());
        ArcadePlayer ap = mgr.player(player.getUniqueId());
        if (ap != null) ap.removeTag(PlayerTag.SPLEEF);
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
        TeamUtils.leave(player, "spleef");
        TeamUtils.leave(player, "spleef1");
        TeamUtils.leave(player, "spleef2");
        TeamUtils.leave(player, "spleef3");
        player.removeScoreboardTag(PlayerTag.SPLEEF.tag());
        player.getInventory().clear();
        player.getActivePotionEffects().forEach(e -> player.removePotionEffect(e.getType()));
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());
        if (world != null) player.teleportAsync(new Location(world, 0.5, 100.0, 0.5));
        if (ap != null) {
            ap.removeTag(PlayerTag.SPLEEF);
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
            p.getInventory().setItem(KIT_SLOT_SHOVEL, SpleefFloors.buildQuitanieves());
            p.getInventory().setItem(1, new ItemStack(Material.SNOWBALL, 16));
            // PLAN §6.1 spleef effects (anvilstorm kit + mining_fatigue).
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
            p.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE,
                    Integer.MAX_VALUE, 99, true, false, true));
        }
    }

    // Unused placeholder kept to avoid an unused-import warning during refactors.
    @SuppressWarnings("unused")
    private static void touchSnowballImport(Snowball s) { s.getShooter(); }
}