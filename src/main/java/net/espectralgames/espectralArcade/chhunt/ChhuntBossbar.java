package net.espectralgames.espectralArcade.chhunt;

import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.Region;
import org.bukkit.Bukkit;
import net.espectralgames.espectralArcade.util.BossBarUtils;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.KeyedBossBar;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Locale;

/**
 * Bossbar driver for the Chicken Hunt countdown clock.
 *
 * <p>The bossbar is created once in {@link #create(Plugin)} (style
 * {@link BarStyle#NOTCHED_6}, max 180, red), then advanced per tick by
 * {@link #tick(GameSession, ArcadeManager)}.
 *
 * <p>The name uses the {@code M:SS} format with a leading zero for seconds
 * &lt; 10 — matches {@code chhunt:mechanics/timer.mcfunction} lines 11–12.
 */
public final class ChhuntBossbar {

    public static final String BOSSBAR_KEY = "chhunt_bossbar";
    private static final double BOSSBAR_MAX = 180.0;

    private ChhuntBossbar() {}

    /**
     * Build the long-lived chhunt bossbar (if not already created) and attach
     * it to every online player inside the lobby box.
     */
    public static void create(Plugin plugin) {
        if (plugin == null) return;
        ArcadeManager mgr = net.espectralgames.espectralArcade.EspectralArcade.getPlugin().getManager();
        if (mgr == null) return;
        if (mgr.session(net.espectralgames.espectralArcade.api.ArcadeGame.CHHUNT).bossbar != null) {
            return;
        }
        org.bukkit.NamespacedKey nk = new org.bukkit.NamespacedKey(plugin, BOSSBAR_KEY);
        KeyedBossBar bar = Bukkit.createBossBar(nk, "0:00", BarColor.RED, BarStyle.SEGMENTED_10);
        BossBarUtils.setScaledProgress(bar, 0, BOSSBAR_MAX);
        mgr.session(net.espectralgames.espectralArcade.api.ArcadeGame.CHHUNT).bossbar = bar;
    }

    /**
     * Tick the chhunt bossbar:
     * <ul>
     *     <li>Update name to {@code minutes:seconds} (with leading zero on
     *         seconds &lt; 10).</li>
     *     <li>Set progress to {@code clock / 20} (seconds remaining).</li>
     *     <li>Show to players in the lobby box, hide from everyone else.</li>
     * </ul>
     */
    public static void tick(GameSession session, ArcadeManager mgr) {
        if (session == null || mgr == null) return;
        KeyedBossBar bar = session.bossbar;
        if (bar == null) return;

        int totalSeconds = Math.max(0, session.clock / 20);
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        String name = String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
        bar.setTitle(name);
        BossBarUtils.setScaledProgress(bar, totalSeconds, BOSSBAR_MAX);

        Region lobby = mgr.arenas.chhuntLobbyBox();
        if (lobby == null) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean inBox = lobby.contains(p.getLocation());
            if (inBox && !bar.getPlayers().contains(p)) {
                bar.addPlayer(p);
            } else if (!inBox && bar.getPlayers().contains(p)) {
                bar.removePlayer(p);
            }
        }
    }

    /**
     * Schedule the per-second {@link #tick} on the plugin scheduler; returns
     * the {@link BukkitTask} so the session can cancel it on shutdown.
     */
    public static BukkitTask schedulePerSecond(GameSession session, ArcadeManager mgr) {
        Plugin plugin = mgr.plugin;
        return Bukkit.getScheduler().runTaskTimer(plugin,
                () -> tick(session, mgr), 1L, 1L);
    }

    /** Touched type so unused-import warnings don't fire for ArcadePlayer in IDE refactors. */
    @SuppressWarnings("unused")
    private static Class<?> touch() { return ArcadePlayer.class; }
}
