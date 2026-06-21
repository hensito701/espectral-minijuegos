package net.espectralgames.espectralArcade.util;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.jetbrains.annotations.Nullable;

/**
 * Scoreboard team wrappers. Mirrors the datapack's {@code team join} / {@code team leave}
 * plus the per-team {@code prefix} and {@code color} modifiers.
 */
public final class TeamUtils {

    private TeamUtils() {}

    /**
     * Create the team if it doesn't exist and apply prefix/color/friendlyFire.
     */
    public static void createOrUpdate(Scoreboard sb, String name, Component prefix,
                                      ChatColor color, boolean friendlyFire) {
        if (sb == null || name == null) return;
        Team team = sb.getTeam(name);
        if (team == null) team = sb.registerNewTeam(name);
        team.prefix(prefix);
        team.color(toNamed(color));
        team.setAllowFriendlyFire(friendlyFire);
    }

    /**
     * Translate the legacy Bukkit {@link ChatColor} into an Adventure {@link net.kyori.adventure.text.format.NamedTextColor}.
     * Returns {@link net.kyori.adventure.text.format.NamedTextColor#WHITE} for {@code null}.
     */
    private static net.kyori.adventure.text.format.NamedTextColor toNamed(ChatColor color) {
        if (color == null) return net.kyori.adventure.text.format.NamedTextColor.WHITE;
        return switch (color) {
            case BLACK         -> net.kyori.adventure.text.format.NamedTextColor.BLACK;
            case DARK_BLUE     -> net.kyori.adventure.text.format.NamedTextColor.DARK_BLUE;
            case DARK_GREEN    -> net.kyori.adventure.text.format.NamedTextColor.DARK_GREEN;
            case DARK_AQUA     -> net.kyori.adventure.text.format.NamedTextColor.DARK_AQUA;
            case DARK_RED      -> net.kyori.adventure.text.format.NamedTextColor.DARK_RED;
            case DARK_PURPLE   -> net.kyori.adventure.text.format.NamedTextColor.DARK_PURPLE;
            case GOLD          -> net.kyori.adventure.text.format.NamedTextColor.GOLD;
            case GRAY          -> net.kyori.adventure.text.format.NamedTextColor.GRAY;
            case DARK_GRAY     -> net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY;
            case BLUE          -> net.kyori.adventure.text.format.NamedTextColor.BLUE;
            case GREEN         -> net.kyori.adventure.text.format.NamedTextColor.GREEN;
            case AQUA          -> net.kyori.adventure.text.format.NamedTextColor.AQUA;
            case RED           -> net.kyori.adventure.text.format.NamedTextColor.RED;
            case LIGHT_PURPLE  -> net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE;
            case YELLOW        -> net.kyori.adventure.text.format.NamedTextColor.YELLOW;
            case WHITE         -> net.kyori.adventure.text.format.NamedTextColor.WHITE;
            default            -> net.kyori.adventure.text.format.NamedTextColor.WHITE;
        };
    }

    public static void join(Player p, String teamName) {
        if (p == null || teamName == null) return;
        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getTeam(teamName);
        if (team == null) team = Bukkit.getScoreboardManager().getMainScoreboard().registerNewTeam(teamName);
        team.addEntry(p.getName());
    }

    public static void leave(Player p, String teamName) {
        if (p == null || teamName == null) return;
        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getTeam(teamName);
        if (team != null) team.removeEntry(p.getName());
    }

    /**
     * Remove {@code p} from every team on the main scoreboard.
     */
    public static void clearPlayerTeams(Player p) {
        if (p == null) return;
        for (Team t : Bukkit.getScoreboardManager().getMainScoreboard().getTeams()) {
            t.removeEntry(p.getName());
        }
    }

    /**
     * Look up the main-scoreboard team name that currently contains {@code p},
     * or {@code null} if the player is teamless.
     */
    public static @Nullable String teamNameOf(Player p) {
        if (p == null) return null;
        Team t = Bukkit.getScoreboardManager().getMainScoreboard().getPlayerTeam(p);
        return t == null ? null : t.getName();
    }

    /**
     * Move {@code p} out of every team on the main scoreboard.
     */
    public static void leaveAll(Player p) {
        clearPlayerTeams(p);
    }
}
