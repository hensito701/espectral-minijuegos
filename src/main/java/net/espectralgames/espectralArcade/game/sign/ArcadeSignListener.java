package net.espectralgames.espectralArcade.game.sign;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.game.MinigameGame;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Optional;

/**
 * Dispatches sign right-clicks to {@link ArcadeManager}. Three flows:
 * <ul>
 *     <li>Sneaking + {@code linkhand} pending → bind the sign (write PDC + append to signs.yml).</li>
 *     <li>Plain right-click on a bound sign → {@code onPlayerJoin} or {@code onPlayerLeave}.</li>
 *     <li>Any other right-click → ignore (don't even un-cancel).</li>
 * </ul>
 *
 * <p>Sign-PDC keys: {@code arcade:game} (string namespace) and {@code arcade:type}
 * (string {@link SignType}). The block-level store is the fast path; signs.yml
 * is the crash-safe backup.
 */
public final class ArcadeSignListener implements Listener {

    public static final NamespacedKey PDC_GAME;
    public static final NamespacedKey PDC_TYPE;

    static {
        PDC_GAME = new NamespacedKey("espectralarcade", "game");
        PDC_TYPE = new NamespacedKey("espectralarcade", "type");
    }

    private final EspectralArcade plugin;

    public ArcadeSignListener() {
        this.plugin = EspectralArcade.getPlugin();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onSignInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = e.getClickedBlock();
        if (block == null) return;
        if (!isSign(block.getType())) return;

        Player player = e.getPlayer();
        Sign sign = (Sign) block.getState();
        // PDC fast-path lookup first; fall back to signs.yml.
        ArcadeSign bound = readPdc(sign);
        if (bound == null) {
            bound = findInYaml(block.getLocation());
        }
        if (bound == null) return;

        // Sneaking + pending linkhand → bind.
        if (player.isSneaking()) {
            Optional<ArcadeSignPlacer.PendingLink> pending =
                    ArcadeSignPlacer.get(player.getUniqueId());
            if (pending.isPresent()) {
                ArcadeSignPlacer.PendingLink link = pending.get();
                // Re-bind with the pending target. We rewrite the PDC and YAML entry.
                writePdc(sign, link.game, link.type);
                persistYaml(sign.getLocation(), link.game, link.type);
                ArcadeSignPlacer.clear(player.getUniqueId());
                player.sendMessage(MiniMessageBuilder.minimessage(
                        "<dark_gray>[<aqua>Arcade<dark_gray>] <gray>➤ <green>Cartel enlazado a "
                                + "<white>" + link.game.displayName() + " <gray>/ <yellow>"
                                + link.type.name() + "<green>."));
                e.setCancelled(true);
                return;
            }
        }

        // Plain click → join or leave.
        ArcadeManager mgr = plugin.getManager();
        GameSession session = mgr.session(bound.game);
        MinigameGame impl = mgr.game(bound.game);
        if (session == null || impl == null) return;

        if (bound.type == SignType.JOIN) {
            impl.onPlayerJoin(session, mgr, player);
        } else {
            impl.onPlayerLeave(session, mgr, player);
        }
        e.setCancelled(true);
    }

    // ---------------------------------------------------------------
    //  Helpers
    // ---------------------------------------------------------------

    private static boolean isSign(Material m) {
        if (m == null) return false;
        String name = m.name();
        return name.endsWith("_SIGN") || name.equals("SIGN");
    }

    private static ArcadeSign readPdc(Sign sign) {
        PersistentDataContainer pdc = sign.getPersistentDataContainer();
        String game = pdc.get(PDC_GAME, PersistentDataType.STRING);
        String type = pdc.get(PDC_TYPE, PersistentDataType.STRING);
        if (game == null || type == null) return null;
        var g = net.espectralgames.espectralArcade.api.ArcadeGame.fromNamespace(game);
        if (g == null) return null;
        SignType t;
        try {
            t = SignType.valueOf(type);
        } catch (IllegalArgumentException ex) {
            return null;
        }
        return new ArcadeSign(sign.getLocation(), g, t);
    }

    private static void writePdc(Sign sign,
                                 net.espectralgames.espectralArcade.api.ArcadeGame g,
                                 SignType t) {
        PersistentDataContainer pdc = sign.getPersistentDataContainer();
        pdc.set(PDC_GAME, PersistentDataType.STRING, g.namespace());
        pdc.set(PDC_TYPE, PersistentDataType.STRING, t.name());
        sign.update();
    }

    private static ArcadeSign findInYaml(org.bukkit.Location loc) {
        EspectralArcade plugin = EspectralArcade.getPlugin();
        if (plugin == null) return null;
        List<ArcadeSign> all = ArcadeSign.loadAll(plugin);
        for (ArcadeSign s : all) {
            if (s.matches(loc)) return s;
        }
        return null;
    }

    private static void persistYaml(org.bukkit.Location loc,
                                    net.espectralgames.espectralArcade.api.ArcadeGame g,
                                    SignType t) {
        EspectralArcade plugin = EspectralArcade.getPlugin();
        if (plugin == null) return;
        new ArcadeSign(loc, g, t).persist(plugin);
    }
}
