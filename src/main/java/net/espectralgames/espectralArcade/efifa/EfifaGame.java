package net.espectralgames.espectralArcade.efifa;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.game.MinigameGame;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.espectralgames.espectralArcade.util.SoundUtils;
import net.espectralgames.espectralArcade.util.TagUtils;
import net.espectralgames.espectralArcade.util.TeamUtils;
import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Armadillo;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Scoreboard;


import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import java.util.concurrent.ThreadLocalRandom;

/**
 * eFIFA state machine — football between {@code ef_red} and {@code ef_blue},
 * armadillo ball tagged {@code balon}, custom enchant {@code efifa:jogo_bonito},
 * 5 minute match clock, goal detection at the two goal boxes.
 *
 * <p>Mirrors the datapack {@code efifa} namespace 1:1 (see
 * {@code docs/PLAN_v1.0.0.md} §4.7). Implements {@link MinigameGame} so
 * {@link ArcadeManager} can route ticks and lifecycle hooks uniformly.
 */
public final class EfifaGame implements MinigameGame {

    private static final Component TEAM_PREFIX_ROOT = MiniMessageBuilder.minimessage(
            "[<b><gray>[<green>EF</green>]</gray></b> <white>"
    );

    private final Random rng = new Random();

    @Override
    public ArcadeGame game() {
        return ArcadeGame.EFIFA;
    }

    // -----------------------------------------------------------------
    //  Scoreboard team wiring — runs lazily once on first use so the
    //  manager's init ordering is irrelevant.
    // -----------------------------------------------------------------

    /**
     * Idempotently create the six eFIFA teams with the per-team colour
     * conventions from the datapack.
     */
    private void ensureTeams() {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        TeamUtils.createOrUpdate(sb, "efifa",
                TEAM_PREFIX_ROOT, org.bukkit.ChatColor.GREEN, false);
        TeamUtils.createOrUpdate(sb, "ef_red", TEAM_PREFIX_ROOT,
                org.bukkit.ChatColor.RED, false);
        TeamUtils.createOrUpdate(sb, "ef_blue", TEAM_PREFIX_ROOT,
                org.bukkit.ChatColor.BLUE, false);
        TeamUtils.createOrUpdate(sb, "ef_waiting", TEAM_PREFIX_ROOT,
                org.bukkit.ChatColor.GRAY, false);
        TeamUtils.createOrUpdate(sb, "ef_display_red", TEAM_PREFIX_ROOT,
                org.bukkit.ChatColor.RED, false);
        TeamUtils.createOrUpdate(sb, "ef_display_blue", TEAM_PREFIX_ROOT,
                org.bukkit.ChatColor.BLUE, false);
    }

    // -----------------------------------------------------------------
    //  onStart
    // -----------------------------------------------------------------

    @Override
    public void onStart(GameSession session, ArcadeManager mgr) {
        ensureTeams();
        // game_id random
        session.gameId = ThreadLocalRandom.current().nextInt(1, 100_000_000);

        // even/odd guard
        int total = session.getPlayerCount();
        session.evenOrOdd = total % 2;
        if (session.evenOrOdd != 0 && session.players.size() > 0) {
            List<UUID> ids = new ArrayList<>(session.players.keySet());
            UUID odd = ids.get(ThreadLocalRandom.current().nextInt(ids.size()));
            Player p = Bukkit.getPlayer(odd);
            if (p != null) {
                TeamUtils.join(p, "ef_waiting");
                ArcadePlayer ap = session.players.get(odd);
                if (ap != null) {
                    ap.removeTag(PlayerTag.EFIFA);
                    ap.removeScoreboardTag(PlayerTag.EFIFA);
                }
                p.sendMessage(MiniMessageBuilder.prefix().append(
                        MiniMessageBuilder.minimessage("<gray>Cola por numero impar de jugadores.")));
            }
        }

        // Reset stats for every participant
        for (ArcadePlayer ap : session.players.values()) {
            ap.stats.put("goals_scored", 0);
            ap.stats.put("goals_assisted", 0);
        }

        // Effects & knockback resistance
        applyParticipantEffects(session, mgr);

        // Random split into red / blue (alternate @r).
        List<UUID> remaining = new ArrayList<>();
        for (UUID u : session.players.keySet()) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            String tn = TeamUtils.teamNameOf(p);
            if (!"ef_waiting".equals(tn)) remaining.add(u);
        }
        Collections.shuffle(remaining, rng);
        boolean red = true;
        for (UUID u : remaining) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            TeamUtils.join(p, red ? "ef_red" : "ef_blue");
            ArcadePlayer ap = session.players.get(u);
            if (ap != null) {
                ap.addTag(red ? PlayerTag.EF_RED : PlayerTag.EF_BLUE);
                ap.addScoreboardTag(red ? PlayerTag.EF_RED : PlayerTag.EF_BLUE);
            }
            red = !red;
        }

        // Start countdown chain
        session.cdOn = true;
        session.cdTimer = 5;
        mgr.scheduler.scheduler().runTaskLater(mgr.plugin, () -> tickCountdown(session, mgr, 4), 20L);
    }

    private void tickCountdown(GameSession session, ArcadeManager mgr, int next) {
        if (!session.cdOn) return;
        Component announce = MiniMessageBuilder.minimessage(
                "<b><green>" + next + "</green></b>");
        for (ArcadePlayer ap : session.players.values()) {
            Player p = Bukkit.getPlayer(ap.uuid);
            if (p != null) p.sendMessage(announce);
        }
        if (next <= 0) {
            // countdown_0: trigger kickoff red
            session.cdOn = false;
            session.gameOn = true;
            session.clockOn = true;
            session.clock = mgr.arenas.efifaMatchDurationTicks();
            EfifaKickoff.kickoffRed(session, mgr);
            return;
        }
        mgr.scheduler.scheduler().runTaskLater(mgr.plugin,
                () -> tickCountdown(session, mgr, next - 1), 20L);
    }

    private void applyParticipantEffects(GameSession session, ArcadeManager mgr) {
        for (UUID u : session.players.keySet()) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            p.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, Integer.MAX_VALUE, 9, true, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, Integer.MAX_VALUE, 9, true, false, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_HEALTH, 10, 9, true, false, true));
            AttributeInstance kb = p.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
            if (kb != null) kb.setBaseValue(10.0d);
        }
    }

    // -----------------------------------------------------------------
    //  tick — per-tick state machine
    // -----------------------------------------------------------------

    @Override
    public void tick(GameSession session, ArcadeManager mgr) {
        if (session == null) return;
        EfifaBossbar.tick(session, mgr);
        EfifaQueue.tryFillQueue(session, mgr);

        if (session.gameOn) {
            detectGoals(session, mgr);
            EfifaScoring.attributeGoalAndAssist(session, mgr);
            cleanupBobbers(mgr);
        }

        if (session.gameOn && session.clockOn && session.clock <= 0) {
            EfifaEnd.end(session, mgr);
        }
    }

    private void detectGoals(GameSession session, ArcadeManager mgr) {
        Location red = mgr.arenas.efifaRedGoal();
        Location blue = mgr.arenas.efifaBlueGoal();
        for (Entity e : mgr.plugin.getServer().getWorld(red.getWorld().getName()).getEntities()) {
            if (!(e instanceof Armadillo a)) continue;
            if (!a.getScoreboardTags().contains("balon")) continue;
            if (EfifaBall.isAtGoal(a, red, 1.5d)) {
                EfifaScoring.goalRed(session, mgr);
                return;
            }
            if (EfifaBall.isAtGoal(a, blue, 1.5d)) {
                EfifaScoring.goalBlue(session, mgr);
                return;
            }
        }
    }

    private void cleanupBobbers(ArcadeManager mgr) {
        org.bukkit.World w = Bukkit.getWorld(mgr.arenas.efifaBallSpawn().getWorld().getName());
        if (w == null) return;
        for (FishHook h : w.getEntitiesByClass(FishHook.class)) {
            // Map a 80-tick "still" predicate — we use a PDC-stamp
            Long firstSeen = h.getPersistentDataContainer()
                    .get(EfifaBall.bobberStillKey(), org.bukkit.persistence.PersistentDataType.LONG);
            long now = w.getTime();
            if (firstSeen == null) {
                h.getPersistentDataContainer().set(EfifaBall.bobberStillKey(),
                        org.bukkit.persistence.PersistentDataType.LONG, now);
            } else if (now - firstSeen >= 80) {
                h.remove();
            }
        }
    }

    // -----------------------------------------------------------------
    //  onEnd / end2
    // -----------------------------------------------------------------

    @Override
    public void onEnd(GameSession session, ArcadeManager mgr) {
        EfifaEnd.end2(session, mgr);
    }

    // -----------------------------------------------------------------
    //  Player join / leave
    // -----------------------------------------------------------------

    @Override
    public void onPlayerJoin(GameSession session, ArcadeManager mgr, Player player) {
        ensureTeams();
        ArcadePlayer ap = mgr.player(player.getUniqueId());
        if (ap == null) {
            ap = ArcadePlayer.of(player);
            mgr.players.put(player.getUniqueId(), ap);
        }
        session.players.put(player.getUniqueId(), ap);
        ap.gameId = session.gameId;

        if (!session.gameOn) {
            TeamUtils.join(player, "efifa");
            ap.addTag(PlayerTag.EFIFA);
            ap.addScoreboardTag(PlayerTag.EFIFA);
            SoundUtils.play(player, "block.wood.break", 0.7f, 1.5f);
            player.sendMessage(MiniMessageBuilder.prefix().append(
                    MiniMessageBuilder.minimessage("<green>Te uniste a eFIFA")));
        } else if (!"ef_waiting".equals(TeamUtils.teamNameOf(player))) {
            TeamUtils.join(player, "ef_waiting");
            ap.addTag(PlayerTag.EF_WAITING);
            ap.addScoreboardTag(PlayerTag.EF_WAITING);
            player.sendMessage(MiniMessageBuilder.prefix().append(
                    MiniMessageBuilder.minimessage("<gray>En cola hasta que haya 2 jugadores.")));
        }
    }

    @Override
    public void onPlayerLeave(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        if (!session.gameOn) {
            TeamUtils.leave(player, "efifa");
        } else {
            String tn = TeamUtils.teamNameOf(player);
            if ("ef_waiting".equals(tn)) {
                TeamUtils.leave(player, "ef_waiting");
            }
        }
        ArcadePlayer ap = session.players.remove(player.getUniqueId());
        if (ap != null) {
            ap.removeTag(PlayerTag.EFIFA);
            ap.removeTag(PlayerTag.EF_RED);
            ap.removeTag(PlayerTag.EF_BLUE);
            ap.removeTag(PlayerTag.EF_WAITING);
            ap.removeScoreboardTag(PlayerTag.EFIFA);
            ap.removeScoreboardTag(PlayerTag.EF_RED);
            ap.removeScoreboardTag(PlayerTag.EF_BLUE);
            ap.removeScoreboardTag(PlayerTag.EF_WAITING);
        }
        session.waiting.remove(player.getUniqueId());
    }

    // -----------------------------------------------------------------
    //  Salvage
    // -----------------------------------------------------------------

    @Override
    public void onSalvage(GameSession session, ArcadeManager mgr, Player player) {
        if (player == null) return;
        TeamUtils.leave(player, "efifa");
        TagUtils.removeAll(player, List.of(
                PlayerTag.EFIFA, PlayerTag.EF_RED, PlayerTag.EF_BLUE,
                PlayerTag.EF_WAITING, PlayerTag.EF_GOAL, PlayerTag.EF_ASSIST));
        player.getInventory().clear();
        player.getActivePotionEffects().forEach(pe -> player.removePotionEffect(pe.getType()));
        Location hub = mgr.arenas.efifaLobbyBox().center(mgr.config.worldName());
        if (hub != null) player.teleportAsync(hub);
    }

    // -----------------------------------------------------------------
    //  Hooks required by MinigameGame
    // -----------------------------------------------------------------

    @Override
    public void onCountdownEnd(GameSession session, ArcadeManager mgr) {
        // EfifaGame runs its own countdown chain inside onStart; nothing to do.
    }

    @Override
    public Collection<ArcadePlayer> participants(GameSession session) {
        return session.players.values();
    }

    /** Self-register so the manager can introspect us as a MinigameGame. */
    public EfifaGame() {
        EspectralArcade.LOGGER.info("EfifaGame loaded");
    }
}
