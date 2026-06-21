package net.espectralgames.espectralArcade.efifa;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.kyori.adventure.text.Component;
import net.espectralgames.espectralArcade.util.BossBarUtils;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.KeyedBossBar;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * eFIFA bossbar — {@code efifa_bossbar} style notched_10, max 300, white,
 * formatted as {@code <score_red> - <score_blue> || MM:SS}.
 *
 * <p>The bossbar is pre-created by {@link ArcadeManager#init(EspectralArcade)};
 * this class just formats the title and gates visibility to the players in
 * the eFIFA pitch.
 */
public final class EfifaBossbar {

    public static final String BOSSBAR_KEY = "efifa_bossbar";

    private EfifaBossbar() {}

    /**
     * Pre-create the bossbar. Mirrors {@link ArcadeManager#init} on the
     * side; round-3 wiring can call this once at boot. Idempotent.
     */
    public static void create(EspectralArcade plugin) {
        if (plugin.getManager().bossbar(new org.bukkit.NamespacedKey(plugin, BOSSBAR_KEY)) != null) {
            return;
        }
        KeyedBossBar bar = Bukkit.createBossBar(
                new org.bukkit.NamespacedKey(plugin, BOSSBAR_KEY),
                "eFIFA",
                BarColor.WHITE,
                BarStyle.SEGMENTED_20);
        BossBarUtils.setScaledProgress(bar, 0, 300);
        plugin.getManager().bossbars.put(bar.getKey(), bar);
        plugin.getManager().session(ArcadeGame.EFIFA).bossbar = bar;
    }

    /**
     * Per-tick update: rebuild the title, set the progress to the elapsed
     * fraction, and add/remove viewers to/from the pitch participants.
     */
    public static void tick(GameSession session, ArcadeManager mgr) {
        KeyedBossBar bar = mgr.session(ArcadeGame.EFIFA).bossbar;
        if (bar == null) return;

        int total = Math.max(1, mgr.arenas.efifaMatchDurationTicks());
        int remaining = Math.max(0, session.clock);
        int elapsed = total - remaining;
        // The bar counts up over the match, max=300.
        bar.setProgress(Math.min(1.0d, elapsed / (double) total));

        int minutes = remaining / (20 * 60);
        int seconds = (remaining / 20) % 60;
        String title = String.format(
                "<white>%d - %d || %d:%02d</white>",
                session.scoreRed, session.scoreBlue, minutes, seconds);
        bar.setTitle(title);

        Collection<? extends Player> pitch = pitchParticipants(session, mgr);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (pitch.contains(p)) {
                if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
            } else {
                if (bar.getPlayers().contains(p)) bar.removePlayer(p);
            }
        }
    }

    private static Collection<? extends Player> pitchParticipants(GameSession session, ArcadeManager mgr) {
        java.util.List<Player> out = new java.util.ArrayList<>();
        for (java.util.UUID u : session.players.keySet()) {
            Player p = Bukkit.getPlayer(u);
            if (p == null) continue;
            // We're "in the pitch" if we're tagged efifa or ef_waiting.
            String t = net.espectralgames.espectralArcade.util.TeamUtils.teamNameOf(p);
            if (t == null) continue;
            if (t.equals("efifa") || t.equals("ef_red") || t.equals("ef_blue") || t.equals("ef_waiting")) {
                out.add(p);
            }
        }
        return out;
    }
}
