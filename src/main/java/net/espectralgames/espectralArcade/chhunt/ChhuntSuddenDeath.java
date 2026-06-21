package net.espectralgames.espectralArcade.chhunt;

import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.UUID;

/**
 * Sudden-death trigger when the chhunt clock reaches 600 (30 s remaining).
 *
 * <p>Mirrors {@code chhunt:mechanics/sudden_death.mcfunction}: tellraw the
 * warning, give chickens glowing 10 s, give hunters infinite speed I.
 */
public final class ChhuntSuddenDeath {

    /** Datapack fires sudden death exactly once at {@code chhunt clock == 600}. */
    public static final int TRIGGER_CLOCK = 600;

    private ChhuntSuddenDeath() {}

    /**
     * Apply sudden-death effects. Idempotent — caller is responsible for
     * gating to {@code clock == 600} (see {@link ChhuntGame#tick}).
     */
    public static void activate(GameSession session, ArcadeManager mgr) {
        if (session == null || mgr == null) return;

        // Playsound for every chhunt-tagged player.
        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 0.5f, 1.0f);
            }
        }
        // Tellraw banner — broadcast.
        mgr.plugin.getServer().sendMessage(banner());

        // Glowing for chickens (10 s).
        for (UUID id : session.chickens) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 10 * 20, 0, true, true, true));
            }
        }
        // Speed I infinite for hunters.
        for (UUID id : session.hunters) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, Integer.MAX_VALUE, 1, true, true, true));
            }
        }
    }

    private static net.kyori.adventure.text.Component banner() {
        return net.kyori.adventure.text.Component.text()
                .append(net.kyori.adventure.text.Component.text("[", net.kyori.adventure.text.format.NamedTextColor.DARK_PURPLE, net.kyori.adventure.text.format.TextDecoration.BOLD))
                .append(net.kyori.adventure.text.Component.text("Chicken Hunt", net.kyori.adventure.text.format.NamedTextColor.RED, net.kyori.adventure.text.format.TextDecoration.BOLD))
                .append(net.kyori.adventure.text.Component.text("]", net.kyori.adventure.text.format.NamedTextColor.DARK_PURPLE, net.kyori.adventure.text.format.TextDecoration.BOLD))
                .append(net.kyori.adventure.text.Component.text(" ¡Últimos 30 segundos!", net.kyori.adventure.text.format.NamedTextColor.AQUA))
                .build();
    }

    /** Tag-touch helper so the PlayerTag import is preserved. */
    @SuppressWarnings("unused")
    private static PlayerTag touch() { return PlayerTag.CHHUNT; }
}
