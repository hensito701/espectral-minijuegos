package net.espectralgames.espectralArcade.chhunt;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.TeamUtils;
import net.espectralgames.espectralArcade.util.TitleUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Role assignment for Chicken Hunt ({@code chhunt:mechanics/choose_victims}).
 *
 * <p>Mirrors the datapack flow:
 * <ol>
 *     <li>Compute {@code total_players} from the roster.</li>
 *     <li>Limit to 16 (cap). TP the first 16 random participants to
 *         {@code (-200 100 -75)}; anyone &gt; 3 blocks from that point is
 *         "kicked by excess".</li>
 *     <li>Pick the chicken count by total players and randomly select that
 *         many chickens; everyone else is a hunter.</li>
 *     <li>Set chicken max_health from the per-total-player table
 *         ({@link net.espectralgames.espectralArcade.config.ArenasConfig#chhuntHealthFor(int)}).</li>
 *     <li>Title each side and append to the session's
 *         {@link GameSession#chickens} / {@link GameSession#hunters} sets.</li>
 * </ol>
 *
 * <p>{@link #chickenCountForTotalPlayers(int)} is pure and unit-tested.
 */
public final class ChhuntRoles {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private ChhuntRoles() {}

    /**
     * Pure helper: how many chickens to assign for the given arena player count.
     * Matches {@code chhunt:mechanics/choose_victims} lines 9–12.
     *
     * @param totalPlayers 1..16 (clamped to the valid range)
     * @return 1 for 1..6, 2 for 7..10, 3 for 11..14, 4 for 15..16
     */
    public static int chickenCountForTotalPlayers(int totalPlayers) {
        int n = Math.max(1, Math.min(16, totalPlayers));
        if (n <= 6) return 1;
        if (n <= 10) return 2;
        if (n <= 14) return 3;
        return 4;
    }

    /**
     * Run {@code choose_victims} for the chhunt session.
     *
     * @param session the active chhunt session
     * @param mgr     the manager (used to look up the world / scoreboard)
     */
    public static void chooseVictims(GameSession session, ArcadeManager mgr) {
        if (session == null || mgr == null) return;

        // 1) Build the live list of participants from the in-memory roster.
        List<UUID> participants = new ArrayList<>();
        for (ArcadePlayer ap : mgr.players()) {
            if (ap != null && ap.hasTag(PlayerTag.CHHUNT)) {
                participants.add(ap.uuid);
            }
        }
        int total = participants.size();
        session.totalPlayers = total;

        if (total < 3) {
            EspectralArcade.LOGGER.warn("chhunt needs 3+ players (current: {})", total);
            return;
        }

        int limit = Math.min(16, total);
        Collections.shuffle(participants, ThreadLocalRandom.current());

        // 2) Ensure the four teams exist with their prefixes + friendlyFire=false.
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        registerTeams(sb);

        // 3) TP first `limit` random participants to (-200 100 -75); the rest are kicked.
        Location tp = new Location(mgr.plugin.getServer().getWorld(mgr.config.worldName()),
                -200, 100, -75);
        for (int i = 0; i < participants.size(); i++) {
            UUID id = participants.get(i);
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;

            if (i < limit) {
                p.teleportAsync(tp);
            } else {
                TeamUtils.leave(p, "chhunt");
                ArcadePlayer ap = mgr.player(id);
                if (ap != null) {
                    ap.removeTag(PlayerTag.CHHUNT);
                    ap.removeScoreboardTag(PlayerTag.CHHUNT);
                }
                sendKickedFromExcess(p);
            }
        }

        // 4) Build the in-arena eligible list — only the TP'd (limit) players,
        //    filtered to those online and inside 3 blocks of the spawn point.
        List<Player> eligible = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            Player p = Bukkit.getPlayer(participants.get(i));
            if (p == null) continue;
            if (p.getWorld() == null || !p.getWorld().equals(tp.getWorld())) continue;
            if (p.getLocation().distanceSquared(tp) > 9.0) continue;
            eligible.add(p);
        }

        // Refresh total from those actually in arena (datapack does the same).
        int effective = eligible.size();
        session.totalPlayers = effective;
        if (effective < 3) {
            EspectralArcade.LOGGER.warn("chhunt: only {} in-arena after TP (need 3+)", effective);
            return;
        }

        // 5) Pick chickens.
        int chickenCount = chickenCountForTotalPlayers(effective);
        Collections.shuffle(eligible, ThreadLocalRandom.current());
        List<Player> chickens = new ArrayList<>(chickenCount);
        for (int i = 0; i < chickenCount && i < eligible.size(); i++) {
            chickens.add(eligible.get(i));
        }
        List<Player> hunters = new ArrayList<>(eligible.size() - chickens.size());
        for (int i = chickenCount; i < eligible.size(); i++) {
            hunters.add(eligible.get(i));
        }

        // 6) Apply team joins and per-side attributes / titles.
        int healthForChickens = mgr.arenas.chhuntHealthFor(effective);
        for (Player p : chickens) {
            TeamUtils.join(p, "ch_chicken");
            ArcadePlayer ap = mgr.player(p.getUniqueId());
            if (ap != null) {
                ap.addTag(PlayerTag.CH_CHICKEN);
                ap.addScoreboardTag(PlayerTag.CH_CHICKEN);
                session.chickens.add(ap.uuid);
            }
            setMaxHealth(p, healthForChickens);
            TitleUtils.show(p,
                    MM.deserialize("<white>Eres un Pollo").decoration(TextDecoration.ITALIC, false),
                    MM.deserialize("<b><red>CORRE POR TU VIDA").decoration(TextDecoration.ITALIC, false));
        }
        for (Player p : hunters) {
            TeamUtils.join(p, "ch_hunter");
            ArcadePlayer ap = mgr.player(p.getUniqueId());
            if (ap != null) {
                ap.addTag(PlayerTag.CH_HUNTER);
                ap.addScoreboardTag(PlayerTag.CH_HUNTER);
                session.hunters.add(ap.uuid);
            }
            TitleUtils.show(p,
                    MM.deserialize("<white>Eres un Cazador").decoration(TextDecoration.ITALIC, false),
                    MM.deserialize("<b><dark_purple>La mercancía intenta escapar").decoration(TextDecoration.ITALIC, false));
        }
    }

    // ---------------------------------------------------------------
    //  Internals
    // ---------------------------------------------------------------

    private static void registerTeams(Scoreboard sb) {
        // Prefix components match chhunt:load.mcfunction lines 1–16.
        TeamUtils.createOrUpdate(sb, "chhunt", prefix(true, NamedTextColor.WHITE),
                ChatColor.WHITE, true);
        TeamUtils.createOrUpdate(sb, "ch_chicken", prefix(false, NamedTextColor.RED),
                ChatColor.RED, false);
        TeamUtils.createOrUpdate(sb, "ch_hunter", prefix(false, NamedTextColor.DARK_PURPLE),
                ChatColor.DARK_PURPLE, false);
        TeamUtils.createOrUpdate(sb, "ch_display_hunter", Component.empty(),
                ChatColor.DARK_PURPLE, false);
    }

    /**
     * Build the team's prefix component.
     * <p>
     * Datapack: <code>[{text:"[",color:dark_purple,bold:true},{text:"CH",color:red,bold:true},
     * {text:"]",color:dark_purple,bold:true},{text:" ",color:white|red|dark_purple,bold:false}]</code>
     *
     * @param lastWhite {@code true} for {@code chhunt} team (white suffix),
     *                  {@code false} to use the team-specific last color
     */
    private static Component prefix(boolean lastWhite, NamedTextColor lastColor) {
        NamedTextColor darkPurple = NamedTextColor.DARK_PURPLE;
        NamedTextColor red = NamedTextColor.RED;
        NamedTextColor suffix = lastWhite ? NamedTextColor.WHITE : lastColor;
        return Component.text()
                .append(Component.text("[", darkPurple, TextDecoration.BOLD))
                .append(Component.text("CH", red, TextDecoration.BOLD))
                .append(Component.text("]", darkPurple, TextDecoration.BOLD))
                .append(Component.text(" ", suffix))
                .build();
    }

    private static void setMaxHealth(Player p, int value) {
        AttributeInstance attr = p.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null) attr.setBaseValue(value);
    }

    private static void sendKickedFromExcess(Player p) {
        Component msg = Component.text()
                .append(Component.text("[", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text("Chicken Hunt", NamedTextColor.RED, TextDecoration.BOLD))
                .append(Component.text("]", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text(" Se te ha sacado de la partida por exceso de jugadores.",
                        NamedTextColor.RED))
                .build();
        p.sendMessage(msg);
    }
}
