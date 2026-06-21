package net.espectralgames.espectralArcade.util;

import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Thin wrapper around {@link Player#playSound} for the datapack's {@code playsound … master @a …}
 * conventions.
 */
public final class SoundUtils {

    private SoundUtils() {}

    public static void play(Player p, String sound, float vol, float pitch) {
        if (p == null || sound == null) return;
        p.playSound(p.getLocation(), sound, SoundCategory.MASTER, vol, pitch);
    }

    public static void playAt(@Nullable World w, double x, double y, double z,
                              String sound, float vol, float pitch) {
        if (w == null || sound == null) return;
        w.playSound(new org.bukkit.Location(w, x, y, z), sound, SoundCategory.MASTER, vol, pitch);
    }
}
