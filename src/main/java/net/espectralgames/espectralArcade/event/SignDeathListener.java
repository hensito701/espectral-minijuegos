package net.espectralgames.espectralArcade.event;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.game.MinigameGame;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Routes {@link PlayerDeathEvent} to the {@link MinigameGame#onPlayerDeath}
 * hook of whichever session the player is currently in.
 *
 * <p>Also supports an optional "split death" pattern: chhunt may implement
 * either {@code onChickenDeath(GameSession, ArcadeManager, Player)} or
 * {@code onHunterDeath(GameSession, ArcadeManager, Player)} which we discover
 * reflectively and call when the player's scoreboard tag matches.
 */
public final class SignDeathListener implements Listener {

    private final EspectralArcade plugin;

    public SignDeathListener() {
        this.plugin = EspectralArcade.getPlugin();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        if (p == null) return;
        ArcadeManager mgr = plugin.getManager();
        if (mgr == null) return;

        for (GameSession s : mgr.sessions.values()) {
            if (!s.players.containsKey(p.getUniqueId())) continue;
            MinigameGame impl = mgr.game(s.game);
            if (impl == null) continue;

            // Default hook — every game gets this.
            impl.onPlayerDeath(s, mgr, p);

            // Optional split hooks (chhunt). We try both; whichever exists wins.
            String chickenTag = "ch_chicken";
            String hunterTag = "ch_hunter";
            if (s.game.name().equals("CHHUNT")) {
                if (p.getScoreboardTags().contains(chickenTag)) {
                    invokeSplit(impl, "onChickenDeath", s, mgr, p);
                } else if (p.getScoreboardTags().contains(hunterTag)) {
                    invokeSplit(impl, "onHunterDeath", s, mgr, p);
                }
            }
        }
    }

    private static void invokeSplit(MinigameGame impl, String methodName,
                                    GameSession s, ArcadeManager mgr, Player p) {
        try {
            Method m = impl.getClass().getMethod(methodName,
                    GameSession.class, ArcadeManager.class, Player.class);
            m.invoke(impl, s, mgr, p);
        } catch (NoSuchMethodException ignored) {
            // Optional hook — no-op.
        } catch (IllegalAccessException | InvocationTargetException ex) {
            EspectralArcade.LOGGER.warn("{} dispatch failed: {}",
                    methodName, ex.getMessage());
        }
    }
}
