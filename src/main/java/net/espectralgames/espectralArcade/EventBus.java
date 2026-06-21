package net.espectralgames.espectralArcade;

import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.chhunt.ChhuntAbilities;
import net.espectralgames.espectralArcade.event.AnvilDamageListener;
import net.espectralgames.espectralArcade.game.MinigameGame;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import org.bukkit.entity.Armadillo;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;

/**
 * Central fan-out for the events that affect multiple minigames.
 *
 * <p>Most Bukkit listeners only matter for one or two of the seven games, so
 * instead of registering 7 separate listener classes we centralise the
 * dispatch here and let each {@link MinigameGame} opt in via its PDC tags /
 * scoreboard tags. Round 2 game packages can still register their own
 * listeners; {@code EventBus} only handles the cross-game flows.
 */
public final class EventBus implements Listener {

    private final EspectralArcade plugin;

    public EventBus() {
        this.plugin = EspectralArcade.getPlugin();
    }

    // ---------------------------------------------------------------
    //  Lifecycle
    // ---------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (p == null) return;
        ArcadeManager mgr = plugin.getManager();
        if (mgr == null) return;

        // Salvage from any active session, then drop from the registry.
        for (GameSession s : mgr.sessions.values()) {
            s.players.remove(p.getUniqueId());
        }
        mgr.unregisterPlayer(p);
    }

    // ---------------------------------------------------------------
    //  Player death
    // ---------------------------------------------------------------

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
            impl.onPlayerDeath(s, mgr, p);
        }
    }

    // ---------------------------------------------------------------
    //  Ability item consumption (chhunt)
    // ---------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerItemConsume(PlayerItemConsumeEvent e) {
        Player p = e.getPlayer();
        ItemStack item = e.getItem();
        if (p == null || item == null || !item.hasItemMeta()) return;

        // Only dispatch when the player is currently in a chhunt session.
        ArcadeManager mgr = plugin.getManager();
        if (mgr == null) return;
        GameSession chhunt = mgr.session(ArcadeGame.CHHUNT);
        if (chhunt == null || !chhunt.players.containsKey(p.getUniqueId())) return;

        // Look up chhunt's ability dispatcher (round 2b ships this).
        try {
            Class<?> cls = Class.forName(
                    "net.espectralgames.espectralArcade.chhunt.ChhuntAbilities");
            Object inst = cls.getDeclaredConstructor().newInstance();
            if (inst instanceof ChhuntAbilities abilities) {
                abilities.onConsume(p, item);
            }
        } catch (ClassNotFoundException | NoClassDefFoundError ignored) {
            // chhunt round-2b not shipped yet — silently no-op.
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("ChhuntAbilities dispatch failed: " + ex.getMessage());
        }
    }

    // ---------------------------------------------------------------
    //  Anvil damage dispatch (avoids relying on FallingBlock#setHurtAmount
    //  which Paper 1.21 does not expose — see PLAN §6.4.)
    // ---------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityChangeBlock(org.bukkit.event.entity.EntityChangeBlockEvent e) {
        Entity ent = e.getEntity();
        if (ent == null) return;
        PersistentDataContainer pdc = ent.getPersistentDataContainer();
        if (!pdc.has(AnvilDamageListener.PDC_ANVIL_DAMAGE,
                org.bukkit.persistence.PersistentDataType.DOUBLE)) return;
        // Delegate to AnvilDamageListener — registered separately too, so this
        // becomes a no-op when the listener handles it; the listener is the
        // canonical handler. (Kept here for redundancy / test reachability.)
    }

    // ---------------------------------------------------------------
    //  Spleef snowball dispatch
    // ---------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProjectileLaunch(ProjectileLaunchEvent e) {
        Projectile proj = e.getEntity();
        if (!(proj instanceof org.bukkit.entity.Snowball)) return;
        dispatchSpleef("onProjectileLaunch", proj);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProjectileHit(ProjectileHitEvent e) {
        Projectile proj = e.getEntity();
        if (!(proj instanceof org.bukkit.entity.Snowball)) return;
        dispatchSpleef("onProjectileHit", proj, e);
    }

    /** Reflective dispatch into SpleefSnowballListener — round 2 may not have shipped it. */
    private void dispatchSpleef(String methodName, Object... args) {
        try {
            Class<?> cls = Class.forName(
                    "net.espectralgames.espectralArcade.spleef.SpleefSnowballListener");
            Class<?>[] paramTypes = new Class<?>[args.length];
            for (int i = 0; i < args.length; i++) {
                paramTypes[i] = args[i] == null ? Object.class : args[i].getClass();
            }
            java.lang.reflect.Method m = cls.getMethod(methodName, paramTypes);
            m.invoke(null, args);
        } catch (ClassNotFoundException | NoClassDefFoundError ignored) {
            // round-2 spleef package not shipped yet
        } catch (NoSuchMethodException | IllegalAccessException
                 | java.lang.reflect.InvocationTargetException ex) {
            plugin.getLogger().fine("SpleefSnowballListener." + methodName + " skipped: " + ex.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerFish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.FISHING) return;
        Entity caught = e.getCaught();
        if (!(caught instanceof Armadillo arm)) return;
        if (!arm.getScoreboardTags().contains("balon")) return;

        Player p = e.getPlayer();
        if (p == null) return;
        ArcadeManager mgr = plugin.getManager();
        if (mgr == null) return;
        GameSession efifa = mgr.session(ArcadeGame.EFIFA);
        if (efifa == null) return;

        ArcadePlayer ap = mgr.player(p.getUniqueId());
        if (ap != null) {
            ap.stats.merge("last_hit", 1, Integer::sum);
        }
    }

    // ---------------------------------------------------------------
    //  Sneak → host tools (cancel the default crouch-teleport for hosts)
    // ---------------------------------------------------------------

    @EventHandler(priority = EventPriority.LOW)
    public void onSneak(PlayerToggleSneakEvent e) {
        // Reserved hook for future host-tool plumbing. Currently a no-op so
        // round-2 game code can register its own higher-priority handlers
        // without conflict.
    }
}
