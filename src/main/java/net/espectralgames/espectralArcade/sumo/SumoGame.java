package net.espectralgames.espectralArcade.sumo;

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
 * Sumo state machine — mirrors {@code sumo:tick} (PLAN §4.4).
 *
 * <p>Lifecycle:
 * <ol>
 *   <li>{@link #onStart} — clone floor, kit + effects, schedule 5→0 countdown.</li>
 *   <li>{@link #tick} — {@link SumoUpgrades#chooseUpgradeForClock} applied every tick
 *       (gated by clock range), void death, win check.</li>
 *   <li>{@link #onEnd} — clear, TP to win_tp, reset session.</li>
 * </ol>
 */
public final class SumoGame implements MinigameGame, Listener {

    private static final int[] COUNTDOWN_STEPS = {5, 4, 3, 2, 1, 0};
    private static final int PRE_GAME_COUNTDOWN_TICKS = 400;
    private static final int WIN_GRACE_TICKS = 20;

    private static final int HOTBAR_SLOT_WEAPON = 0;

    public SumoGame() {}

    @Override
    public ArcadeGame game() { return ArcadeGame.SUMO; }

    // ---------------------------------------------------------------
    //  onStart
    // ---------------------------------------------------------------

    @Override
    public void onStart(GameSession session, ArcadeManager mgr) {
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());
        if (world == null) return;

        session.gameId = ThreadLocalRandom.current().nextInt(1, 100_000_000);

        // Clone floor source → dest.
        Region src = plugin.getArenasConfig().sumoFloorSourceFrom();
        if (src != null && src.volume() > 0) {
            try {
                Location dest = plugin.getArenasConfig().sumoWinTp().clone();
                dest.setY(84);
                BlockCopy.clone(world,
                        new Location(world, src.minX, src.minY, src.minZ),
                        src.maxX() - src.minX + 1,
                        src.maxY() - src.minY + 1,
                        src.maxZ() - src.minZ + 1,
                        dest);
            } catch (Exception ex) {
                EspectralArcade.LOGGER.warn("Sumo floor clone failed: {}", ex.getMessage());
            }
        }

        List<Player> tagged = new ArrayList<>();
        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) tagged.add(p);
        }
        Spreadplayers.spread(world, tagged, -100.0, -75.0, 2.0, 8.0, true);
        applyKit(tagged);

        session.cdOn = true;
        session.cdTimer = PRE_GAME_COUNTDOWN_TICKS;
        session.clockOn = true;
        scheduleCountdown(session, mgr);

        EspectralArcade.LOGGER.info("Sumo started: gameId={}, participants={}",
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
                    ? "<b><dark_gray>[<gold>Sumo<dark_gray>]</b> <green>¡YA!"
                    : "<b><dark_gray>[<gold>Sumo<dark_gray>]</b> <aqua>" + number;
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

        // Upgrade application (every tick, gated by clock range).
        SumoUpgrades.applyUpgrade(session, mgr);

        // Void death.
        Region voidBox = plugin.getArenasConfig().sumoVoidBox();
        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) continue;
            if (voidBox != null && voidBox.contains(p.getLocation())) {
                onPlayerLeave(session, mgr, p);
            }
        }

        // Win check.
        if (session.clock >= WIN_GRACE_TICKS && session.getPlayerCount() <= 1) {
            onEnd(session, mgr);
        }
    }

    // ---------------------------------------------------------------
    //  onEnd
    // ---------------------------------------------------------------

    @Override
    public void onEnd(GameSession session, ArcadeManager mgr) {
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());

        Location winTp = plugin.getArenasConfig().sumoWinTp();

        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) continue;
            p.getInventory().clear();
            p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
            TeamUtils.leave(p, "sumo");
            p.removeScoreboardTag(PlayerTag.SUMO.tag());
            if (winTp != null && winTp.getWorld() != null) p.teleportAsync(winTp);
        }

        if (session.getPlayerCount() == 1) {
            UUID winnerId = session.players.keySet().iterator().next();
            Player winner = Bukkit.getPlayer(winnerId);
            if (winner != null && winner.isOnline()) {
                String raw = mgr.lang.game(game(), "victory").replace("%user%", winner.getName());
                winner.sendMessage(MiniMessageBuilder.minimessage(
                        "<b><dark_gray>[<gold>Sumo<dark_gray>]</b> <green>" + raw));
            }
        }

        session.cancelTasks();
        session.reset();
        HandlerList.unregisterAll(this);
        if (world != null) {
            // No-op cleanup placeholder.
        }
        EspectralArcade.LOGGER.info("Sumo ended: gameId={}", session.gameId);
    }

    // ---------------------------------------------------------------
    //  Player join / leave
    // ---------------------------------------------------------------

    @Override
    public void onPlayerJoin(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        player.addScoreboardTag(PlayerTag.SUMO.tag());
        TeamUtils.join(player, "sumo");
        ArcadePlayer ap = mgr.player(player.getUniqueId());
        if (ap != null) {
            ap.addTag(PlayerTag.SUMO);
            ap.gameId = session.gameId;
        }
        SoundUtils.play(player, "block.note_block.pling", 1.0f, 1.2f);
    }

    @Override
    public void onPlayerLeave(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        TeamUtils.leave(player, "sumo");
        player.removeScoreboardTag(PlayerTag.SUMO.tag());
        ArcadePlayer ap = mgr.player(player.getUniqueId());
        if (ap != null) ap.removeTag(PlayerTag.SUMO);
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
        TeamUtils.leave(player, "sumo");
        player.removeScoreboardTag(PlayerTag.SUMO.tag());
        player.getInventory().clear();
        player.getActivePotionEffects().forEach(e -> player.removePotionEffect(e.getType()));
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());
        if (world != null) player.teleportAsync(new Location(world, 0.5, 100.0, 0.5));
        if (ap != null) {
            ap.removeTag(PlayerTag.SUMO);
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
            // PLAN §6.1 sumo effects (no night_vision).
            p.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION,
                    Integer.MAX_VALUE, 9, true, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,
                    Integer.MAX_VALUE, 9, true, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS,
                    Integer.MAX_VALUE, 49, true, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_HEALTH,
                    200, 9, true, false, true));
        }
    }
}