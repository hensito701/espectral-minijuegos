package net.espectralgames.espectralArcade.efifa;

import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.espectralgames.espectralArcade.util.TeamUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Mid-game join queue. Mirrors the datapack's
 * {@code efifa:queue/try_fill_queue} — when a match is in progress and the
 * waiting set has at least 2 players, two of them are promoted to a team
 * (one red, one blue) and given the kit.
 */
public final class EfifaQueue {

    private EfifaQueue() {}

    /**
     * Promote up to 2 players from the waiting set into the active teams.
     * No-op when {@code session.gameOn} is false or fewer than 2 waiters.
     */
    public static void tryFillQueue(GameSession session, ArcadeManager mgr) {
        if (session == null || !session.gameOn) return;
        if (session.waiting.size() < 2) return;

        List<UUID> pending = new ArrayList<>(session.waiting);
        UUID toRed   = pending.get(0);
        UUID toBlue  = pending.get(1);
        session.waiting.remove(toRed);
        session.waiting.remove(toBlue);

        lsRed(session, mgr, toRed);
        lsBlue(session, mgr, toBlue);
    }

    /**
     * Promote {@code who} to {@code ef_red}, give them the kit, and TP them
     * to the red spread anchor.
     */
    public static void lsRed(GameSession session, ArcadeManager mgr, UUID who) {
        promote(session, mgr, who, "ef_red", PlayerTag.EF_RED, mgr.arenas.efifaRedKickoffSpread());
    }

    /**
     * Promote {@code who} to {@code ef_blue}, give them the kit, and TP them
     * to the blue spread anchor.
     */
    public static void lsBlue(GameSession session, ArcadeManager mgr, UUID who) {
        promote(session, mgr, who, "ef_blue", PlayerTag.EF_BLUE, mgr.arenas.efifaBlueKickoffSpread());
    }

    private static void promote(GameSession session, ArcadeManager mgr, UUID who,
                                String teamName, PlayerTag tag, org.bukkit.Location spreadAnchor) {
        Player p = Bukkit.getPlayer(who);
        if (p == null) return;
        TeamUtils.join(p, teamName);
        ArcadePlayer ap = mgr.player(who);
        if (ap != null) {
            ap.removeTag(PlayerTag.EF_WAITING);
            ap.addTag(tag);
            ap.removeScoreboardTag(PlayerTag.EF_WAITING);
            ap.addScoreboardTag(tag);
        }
        org.bukkit.World w = Bukkit.getWorld(spreadAnchor.getWorld().getName());
        if (w != null) {
            int y = w.getHighestBlockYAt(spreadAnchor.getBlockX(), spreadAnchor.getBlockZ()) + 1;
            p.teleportAsync(new org.bukkit.Location(w, spreadAnchor.getX() + 0.5, y + 1, spreadAnchor.getZ() + 0.5));
        }
        EfifaItems.giveKit(session, mgr, ap);
        p.sendMessage(MiniMessageBuilder.prefix().append(
                MiniMessageBuilder.minimessage(
                        "<green>¡Entraste al partido! Equipado.</green>")));
    }
}
