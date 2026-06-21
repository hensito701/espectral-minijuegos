package net.espectralgames.espectralArcade.efifa;

import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.espectralgames.espectralArcade.util.TeamUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.entity.Armadillo;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;

import java.time.Duration;
import java.util.UUID;

/**
 * End-of-match flow for eFIFA. Mirrors the datapack's
 * {@code efifa:end} (title per team, broadcast, fireworks for winner) and
 * {@code efifa:end2} (reset scores / clock, team leave, clear inventory,
 * TP to hub, clear tags).
 */
public final class EfifaEnd {

    private EfifaEnd() {}

    /**
     * End the match: stop the clock, kill the ball, show win/loss titles,
     * broadcast the result, schedule {@link #end2} in 5s (tie) or 8s
     * (non-tie), and fire fireworks for the winning team.
     */
    public static void end(GameSession session, ArcadeManager mgr) {
        session.clockOn = false;
        session.gameOn = false;

        // Kill the ball.
        for (Armadillo a : Bukkit.getWorld(mgr.arenas.efifaBallSpawn().getWorld().getName())
                .getEntitiesByClass(Armadillo.class)) {
            if (a.getScoreboardTags().contains(EfifaBall.BALON_TAG)) {
                a.remove();
                break;
            }
        }

        boolean tie = session.scoreRed == session.scoreBlue;
        int r = session.scoreRed;
        int b = session.scoreBlue;

        // Per-team title
        for (UUID u : session.players.keySet()) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            String tn = TeamUtils.teamNameOf(p);
            Component main;
            Component sub;
            if (tie) {
                main = MiniMessageBuilder.minimessage("<b><gold>EMPATE</gold></b>");
                sub = MiniMessageBuilder.minimessage("<gray>" + r + " - " + b + "</gray>");
            } else if ("ef_red".equals(tn) == (r > b)) {
                // team whose score matches the larger number wins
                main = MiniMessageBuilder.minimessage("<b><green>¡GANASTE!</green></b>");
                sub = MiniMessageBuilder.minimessage("<gray>" + r + " - " + b + "</gray>");
            } else {
                main = MiniMessageBuilder.minimessage("<b><red>PERDISTE</red></b>");
                sub = MiniMessageBuilder.minimessage("<gray>" + r + " - " + b + "</gray>");
            }
            p.showTitle(Title.title(main, sub, Title.Times.times(
                    Duration.ofMillis(400), Duration.ofMillis(3000), Duration.ofMillis(400))));
        }

        // Broadcast
        String broadcast = tie
                ? "<gold>El partido ha terminado en empate, " + r + "-" + b + "</gold>"
                : (r > b
                    ? "<red>El partido termina con victoria del equipo rojo, " + r + "-" + b + "</red>"
                    : "<blue>El partido termina con victoria del equipo azul, " + r + "-" + b + "</blue>");
        Component bc = MiniMessageBuilder.minimessage(broadcast);
        for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(bc);

        // Fireworks for winning team
        if (!tie) {
            java.util.List<UUID> winners = new java.util.ArrayList<>();
            String winnerTeam = r > b ? "ef_red" : "ef_blue";
            for (UUID u : session.players.keySet()) {
                Player p = Bukkit.getPlayer(u);
                if (p == null) continue;
                if (winnerTeam.equals(TeamUtils.teamNameOf(p))) winners.add(u);
            }
            for (UUID u : winners) {
                Player p = Bukkit.getPlayer(u);
                if (p != null) firework(p.getLocation(),
                        r > b ? Color.RED : Color.BLUE);
            }
        }

        // Schedule end2: 5s for tie, 8s otherwise
        long delayTicks = tie ? 100L : 160L;
        mgr.scheduler.scheduler().runTaskLater(mgr.plugin, () -> end2(session, mgr), delayTicks);
    }

    /**
     * Reset scores, clock, leave teams, clear inventory, TP to hub.
     */
    public static void end2(GameSession session, ArcadeManager mgr) {
        session.scoreRed = 0;
        session.scoreBlue = 0;
        session.clock = mgr.arenas.efifaMatchDurationTicks();
        session.gaCode = 0;
        session.waiting.clear();

        for (UUID u : session.players.keySet()) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            TeamUtils.leaveAll(p);
            p.getInventory().clear();
            p.getInventory().setItemInOffHand(null);
            p.getActivePotionEffects().forEach(pe -> p.removePotionEffect(pe.getType()));
            ArcadePlayer ap = mgr.player(u);
            if (ap != null) {
                for (PlayerTag t : new PlayerTag[]{
                        PlayerTag.EFIFA, PlayerTag.EF_RED, PlayerTag.EF_BLUE,
                        PlayerTag.EF_WAITING, PlayerTag.EF_GOAL, PlayerTag.EF_ASSIST}) {
                    ap.removeTag(t);
                    ap.removeScoreboardTag(t);
                }
            }
            org.bukkit.Location hub = mgr.arenas.efifaLobbyBox().center(mgr.config.worldName());
            if (hub != null) p.teleportAsync(hub);
        }
    }

    private static void firework(org.bukkit.Location at, Color color) {
        Firework fw = (Firework) at.getWorld().spawnEntity(at, EntityType.FIREWORK_ROCKET);
        FireworkMeta meta = fw.getFireworkMeta();
        meta.addEffect(FireworkEffect.builder()
                .with(FireworkEffect.Type.BALL_LARGE)
                .withColor(color)
                .withFade(Color.WHITE)
                .build());
        meta.setPower(1);
        fw.setFireworkMeta(meta);
    }
}
