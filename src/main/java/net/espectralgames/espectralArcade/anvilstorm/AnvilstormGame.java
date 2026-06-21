package net.espectralgames.espectralArcade.anvilstorm;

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
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Anvilstorm state machine — mirrors {@code anvilstorm:tick}.
 *
 * <p>Lifecycle (PLAN §4.2):
 * <ol>
 *   <li>{@link #onStart} — generate gameId, spreadplayers, kit, schedule countdown, {@code clockOn=1}.</li>
 *   <li>{@link #tick} — anvil pattern, win check, lobby-box cleanup.</li>
 *   <li>{@link #onEnd} — clear, reset jump_strength, TP to win_tp, reset session.</li>
 * </ol>
 */
public final class AnvilstormGame implements MinigameGame, Listener {

    private static final int[] COUNTDOWN_STEPS = {5, 4, 3, 2, 1, 0};
    private static final int PRE_GAME_COUNTDOWN_TICKS = 400;
    private static final Attribute JUMP = Attribute.JUMP_STRENGTH;
    private static final double VANILLA_JUMP = 0.4;

    private Location anvilSpawn;
    private Location winTp;

    public AnvilstormGame() {}

    @Override
    public ArcadeGame game() { return ArcadeGame.ANVILSTORM; }

    @Override
    public void onStart(GameSession session, ArcadeManager mgr) {
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());
        if (world == null) {
            EspectralArcade.LOGGER.warn("Anvilstorm: world not loaded");
            return;
        }
        anvilSpawn = plugin.getArenasConfig().anvilstormAnvilSpawn();
        winTp      = plugin.getArenasConfig().anvilstormWinTp();

        session.gameId = ThreadLocalRandom.current().nextInt(1, 100_000_000);

        Region from = plugin.getArenasConfig().anvilstormFloorResetFrom();
        Region to   = plugin.getArenasConfig().anvilstormFloorResetTo();
        if (from != null && to != null && from.volume() == to.volume()) {
            try {
                BlockCopy.clone(world,
                        new Location(world, from.minX, from.minY, from.minZ),
                        from.maxX() - from.minX + 1,
                        from.maxY() - from.minY + 1,
                        from.maxZ() - from.minZ + 1,
                        new Location(world, to.minX, to.minY, to.minZ));
            } catch (Exception ex) {
                EspectralArcade.LOGGER.warn("Anvilstorm floor clone failed: {}", ex.getMessage());
            }
        }

        List<Player> tagged = new ArrayList<>();
        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) tagged.add(p);
        }
        Spreadplayers.spread(world, tagged, 200.0, -75.0, 2.0, 8.0, true);
        applyKit(tagged);

        session.cdOn = true;
        session.cdTimer = PRE_GAME_COUNTDOWN_TICKS;
        session.clockOn = true;
        scheduleCountdown(session, mgr);

        EspectralArcade.LOGGER.info("Anvilstorm started: gameId={}, participants={}",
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
                    ? "<b><dark_gray>[<red>Anvilstorm<dark_gray>]</b> <green>¡YA!"
                    : "<b><dark_gray>[<red>Anvilstorm<dark_gray>]</b> <aqua>" + number;
            p.sendActionBar(MiniMessageBuilder.minimessage(text));
            SoundUtils.play(p, "block.note_block.pling", 1.0f, 1.0f);
        }
    }

    @Override
    public void tick(GameSession session, ArcadeManager mgr) {
        if (!session.gameOn) return;
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());
        if (world == null) return;

        spawnAnvils(session, mgr, world);

        if (AnvilstormRain.isBurstAnnouncement(session.clock)) {
            broadcastBurst(session, mgr);
        }

        if (session.clock >= AnvilstormRain.WIN_GRACE_TICKS && session.getPlayerCount() <= 1) {
            onEnd(session, mgr);
            return;
        }

        Region lobbyBox = plugin.getArenasConfig().anvilstormLobbyBox();
        if (lobbyBox != null) {
            for (Item it : world.getEntitiesByClass(Item.class)) {
                if (it == null || it.isDead()) continue;
                if (lobbyBox.contains(it.getLocation())) it.remove();
            }
        }

        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) continue;
            if (p.getLocation().getBlockY() < 50) {
                onPlayerLeave(session, mgr, p);
            }
        }
    }

    /**
     * Spawn the burst of falling-block anvils at {@code anvilstormAnvilSpawn}.
     * Each gets PDC {@code arcade:anvil_damage=10.0} so round 3's
     * {@code AnvilDamageListener} can apply the correct damage.
     */
    static void spawnAnvils(GameSession session, ArcadeManager mgr, World world) {
        if (world == null) return;
        EspectralArcade plugin = mgr.plugin;
        Location spawn = plugin.getArenasConfig().anvilstormAnvilSpawn();
        if (spawn == null) return;
        int count = AnvilstormRain.anvilCountForClock(session.clock);
        NamespacedKey dmgKey = new NamespacedKey(plugin, AnvilstormRain.PDC_ANVIL_DAMAGE);

        for (int i = 0; i < count; i++) {
            FallingBlock fb = world.spawn(spawn, FallingBlock.class, e -> {
                e.setBlockData(Bukkit.createBlockData(Material.ANVIL));
                e.setHurtEntities(true);
                e.setSilent(true);
                e.setDropItem(false);
                e.setTicksLived(1);
            });
            fb.getPersistentDataContainer().set(dmgKey, PersistentDataType.DOUBLE,
                    AnvilstormRain.DEFAULT_ANVIL_DAMAGE);
        }

        if (count > 1) {
            // Nudge subsequent anvils so they don't all stack on one block.
            for (int i = 1; i < count; i++) {
                double dx = ThreadLocalRandom.current().nextDouble(-3.0, 3.0);
                double dz = ThreadLocalRandom.current().nextDouble(-3.0, 3.0);
                world.spawn(spawn.clone().add(dx, 0.0, dz), FallingBlock.class, e -> {
                    e.setBlockData(Bukkit.createBlockData(Material.ANVIL));
                    e.setHurtEntities(true);
                    e.setSilent(true);
                    e.setDropItem(false);
                    e.setTicksLived(1);
                    e.getPersistentDataContainer().set(dmgKey, PersistentDataType.DOUBLE,
                            AnvilstormRain.DEFAULT_ANVIL_DAMAGE);
                });
            }
        }
    }

    private void broadcastBurst(GameSession session, ArcadeManager mgr) {
        String key = AnvilstormRain.announcementLangKey(session.clock);
        if (key == null) return;
        String raw = mgr.lang.game(game(), key);
        Component msg = MiniMessageBuilder.gamePrefix(game()).append(MiniMessageBuilder.minimessage(raw));
        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) p.sendMessage(msg);
        }
        if (anvilSpawn != null) {
            SoundUtils.playAt(anvilSpawn.getWorld(),
                    anvilSpawn.getX(), anvilSpawn.getY(), anvilSpawn.getZ(),
                    "block.anvil.land", 1.0f, 0.8f);
        }
    }

    @Override
    public void onEnd(GameSession session, ArcadeManager mgr) {
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());

        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) continue;
            p.getInventory().clear();
            p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
            if (p.getAttribute(JUMP) != null) p.getAttribute(JUMP).setBaseValue(VANILLA_JUMP);
            if (winTp != null && winTp.getWorld() != null) p.teleportAsync(winTp);
            TeamUtils.leave(p, "anvilstorm");
            p.removeScoreboardTag(PlayerTag.ANVILSTORM.tag());
        }

        if (session.getPlayerCount() == 1) {
            UUID winnerId = session.players.keySet().iterator().next();
            Player winner = Bukkit.getPlayer(winnerId);
            if (winner != null && winner.isOnline()) {
                String raw = mgr.lang.game(game(), "victory").replace("%user%", winner.getName());
                winner.showTitle(Title.title(
                        MiniMessageBuilder.minimessage("<green>¡Victoria!"),
                        MiniMessageBuilder.minimessage(raw),
                        Title.Times.times(Duration.ofMillis(1000),
                                Duration.ofMillis(3000),
                                Duration.ofMillis(1000))));
            }
        }

        session.cancelTasks();
        session.reset();
        if (world != null) {
            world.getEntitiesByClass(FallingBlock.class).stream()
                    .filter(fb -> fb.getBlockData().getMaterial() == Material.ANVIL)
                    .forEach(org.bukkit.entity.Entity::remove);
        }
        HandlerList.unregisterAll(this);
        EspectralArcade.LOGGER.info("Anvilstorm ended: gameId={}", session.gameId);
    }

    @Override
    public void onPlayerJoin(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        player.addScoreboardTag(PlayerTag.ANVILSTORM.tag());
        TeamUtils.join(player, "anvilstorm");
        ArcadePlayer ap = mgr.player(player.getUniqueId());
        if (ap != null) {
            ap.addTag(PlayerTag.ANVILSTORM);
            ap.gameId = session.gameId;
        }
        SoundUtils.play(player, "block.note_block.pling", 1.0f, 1.2f);
    }

    @Override
    public void onPlayerLeave(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        TeamUtils.leave(player, "anvilstorm");
        player.removeScoreboardTag(PlayerTag.ANVILSTORM.tag());
        ArcadePlayer ap = mgr.player(player.getUniqueId());
        if (ap != null) ap.removeTag(PlayerTag.ANVILSTORM);
        player.getInventory().clear();
        player.getActivePotionEffects().forEach(e -> player.removePotionEffect(e.getType()));
        if (player.getAttribute(JUMP) != null) player.getAttribute(JUMP).setBaseValue(VANILLA_JUMP);
        session.players.remove(player.getUniqueId());
    }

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
        TeamUtils.leave(player, "anvilstorm");
        player.removeScoreboardTag(PlayerTag.ANVILSTORM.tag());
        player.getInventory().clear();
        player.getActivePotionEffects().forEach(e -> player.removePotionEffect(e.getType()));
        EspectralArcade plugin = mgr.plugin;
        World world = plugin.getServer().getWorld(plugin.getArcadeConfig().worldName());
        if (world != null) player.teleportAsync(new Location(world, 0.5, 100.0, 0.5));
        if (ap != null) {
            ap.removeTag(PlayerTag.ANVILSTORM);
            ap.gameId = session.gameId;
        }
    }

    @Override
    public Collection<ArcadePlayer> participants(GameSession session) {
        return session.players.values();
    }

    private static void applyKit(Collection<Player> players) {
        for (Player p : players) {
            if (p == null || !p.isOnline()) continue;
            p.getInventory().clear();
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
        }
    }
}