package net.espectralgames.espectralArcade.manager;

import net.espectralgames.espectralArcade.EspectralArcade;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

/**
 * Drives the per-tick (1) and per-second (20) manager loops.
 *
 * <p>Mirrors the datapack's {@code minecraft:tick} (1-tick) and
 * {@code schedule function … 20t} (1-second) cadences.
 */
public final class TickScheduler {

    private final EspectralArcade plugin;
    private BukkitTask tickTask;
    private BukkitTask secondTask;

    public TickScheduler(EspectralArcade plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (plugin == null) return;
        // 1-tick loop — called every server tick.
        this.tickTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (plugin.getManager() != null) {
                    plugin.getManager().tick();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);

        // 20-tick (1-second) loop — matches datapack's `schedule function … 20t`.
        this.secondTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (plugin.getManager() != null) {
                    plugin.getManager().secondTick();
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    public void stop() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        if (secondTask != null) {
            secondTask.cancel();
            secondTask = null;
        }
    }

    public boolean isRunning() {
        return (tickTask != null && !tickTask.isCancelled())
                && (secondTask != null && !secondTask.isCancelled());
    }

    /**
     * Re-export of {@link Bukkit#getScheduler()} for callers that want to register
     * ad-hoc delayed tasks from the same scheduler view.
     */
    public org.bukkit.scheduler.BukkitScheduler scheduler() {
        return Bukkit.getScheduler();
    }
}
