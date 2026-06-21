package net.espectralgames.espectralArcade.util;

import org.bukkit.boss.BossBar;
import org.bukkit.boss.KeyedBossBar;

/**
 * Utility helpers for boss bar scaling in Paper 1.21.11+.
 *
 * <p>Paper removed {@code BossBar.setMax(int)} so the bar's range must be
 * expressed as a fraction via {@code setProgress(value/max)}. This wrapper
 * keeps call sites readable while normalizing the 0..max API.
 */
public final class BossBarUtils {

    private BossBarUtils() {}

    /**
     * Apply a scaled progress value to the boss bar.
     *
     * @param bar   the boss bar
     * @param value the raw progress value
     * @param max   the maximum value; if {@code <= 0} the progress is forced to 0
     */
    public static void setScaledProgress(BossBar bar, double value, double max) {
        if (bar == null) return;
        double progress;
        if (max <= 0.0d) {
            progress = 0.0d;
        } else {
            progress = value / max;
            if (progress < 0.0d) progress = 0.0d;
            if (progress > 1.0d) progress = 1.0d;
        }
        bar.setProgress(progress);
    }

    /**
     * Convenience overload accepting {@link KeyedBossBar}.
     */
    public static void setScaledProgress(KeyedBossBar bar, double value, double max) {
        setScaledProgress((BossBar) bar, value, max);
    }
}
