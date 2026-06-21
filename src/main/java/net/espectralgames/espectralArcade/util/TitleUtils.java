package net.espectralgames.espectralArcade.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Collection;

/**
 * Title/subtitle helpers — defaults mirror the datapack's
 * {@code title @s times 20 60 20} (1s in, 3s stay, 1s out).
 */
public final class TitleUtils {

    /** 20 ticks = 1000ms in, 60 ticks = 3000ms stay, 20 ticks = 1000ms out. */
    public static final int DEFAULT_IN_TICKS = 20;
    public static final int DEFAULT_STAY_TICKS = 60;
    public static final int DEFAULT_OUT_TICKS = 20;

    private static final Duration DEFAULT_IN  = Duration.ofMillis(DEFAULT_IN_TICKS * 50L);
    private static final Duration DEFAULT_STAY = Duration.ofMillis(DEFAULT_STAY_TICKS * 50L);
    private static final Duration DEFAULT_OUT = Duration.ofMillis(DEFAULT_OUT_TICKS * 50L);

    private TitleUtils() {}

    public static void show(Player p, Component main) {
        showWithTimes(p, main, Component.empty(), DEFAULT_IN_TICKS, DEFAULT_STAY_TICKS, DEFAULT_OUT_TICKS);
    }

    public static void show(Player p, Component main, Component sub) {
        showWithTimes(p, main, sub, DEFAULT_IN_TICKS, DEFAULT_STAY_TICKS, DEFAULT_OUT_TICKS);
    }

    public static void show(Collection<? extends Player> ps, Component main) {
        if (ps == null) return;
        for (Player p : ps) show(p, main);
    }

    public static void showWithTimes(Player p, Component main, Component sub,
                                     int inTicks, int stayTicks, int outTicks) {
        if (p == null) return;
        Title.Times times = Title.Times.times(
                Duration.ofMillis(inTicks * 50L),
                Duration.ofMillis(stayTicks * 50L),
                Duration.ofMillis(outTicks * 50L));
        Title title = Title.title(main, sub, times);
        p.showTitle(title);
    }
}
