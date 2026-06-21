package net.espectralgames.espectralArcade.lobby;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.List;
import java.util.ArrayList;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.BookMeta;

/**
 * Lobby book — a {@code written_book} handed to hosts and any player who runs
 * {@code /arcade book}. One page, four clickable lines, each running
 * {@code /arcade start <ns>} via the player's client.
 *
 * <p>Mirrors the datapack's {@code lobby:libro} (single page, four buttons).
 * The 4 entries are the four "easy" round-2 games: anvilstorm, spleef, sumo,
 * tntrun — colour-matched to the corresponding datapack team prefixes. Chhunt
 * and efifa have dedicated sign flow (3+ and 6+ players respectively) so they
 * do not appear in the book.
 *
 * <p>BookMeta-based, no MiniMessage page content — the BookMeta API only
 * accepts legacy {@code Component} pages with {@code ClickEvent}. We compose
 * each line as a clickable {@link Component} joined by newlines.
 */
public final class LobbyBookBuilder {

    private LobbyBookBuilder() {}

    /** ns entries shown in the lobby book (round-2 easy games). */
    private static final ArcadeGame[] BOOK_GAMES = {
            ArcadeGame.ANVILSTORM,
            ArcadeGame.SPLEEF,
            ArcadeGame.SUMO,
            ArcadeGame.TNTRUN,
    };

    /**
     * Build the lobby book. Each line is a clickable component whose
     * {@link ClickEvent#runCommand(String)} fires {@code /arcade start <ns>}.
     */
    private static NamedTextColor colorOf(ArcadeGame g) {
        return switch (g) {
            case ANVILSTORM -> NamedTextColor.DARK_GRAY;
            case SPLEEF -> NamedTextColor.AQUA;
            case SUMO -> NamedTextColor.LIGHT_PURPLE;
            case TNTRUN -> NamedTextColor.DARK_RED;
            default -> NamedTextColor.WHITE;
        };
    }

    public static ItemStack build(EspectralArcade plugin) {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        ItemMeta meta = book.getItemMeta();
        if (!(meta instanceof BookMeta bookMeta)) return book;

        bookMeta.setTitle("Minijuegos");
        bookMeta.setAuthor("Espectral");

        Component title = MiniMessageBuilder.minimessage(
                "<b><gradient:gold:yellow>Minijuegos Espectral</gradient></b>")
                .decoration(TextDecoration.ITALIC, false);

        bookMeta.displayName(title);

        // 4 clickable lines, newline-separated.
        List<Component> lines = new ArrayList<>(BOOK_GAMES.length);
        for (ArcadeGame g : BOOK_GAMES) {
            Component line = Component.text("▶ ")
                    .append(Component.text(g.displayName(), colorOf(g)))
                    .clickEvent(ClickEvent.runCommand("/arcade start " + g.namespace()))
                    .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(
                            Component.text("Click para iniciar ", NamedTextColor.GRAY)
                                    .append(Component.text(g.displayName(), colorOf(g)))))
                    .decoration(TextDecoration.ITALIC, false);
            lines.add(line);
        }

        // Build the page by joining the Component list with a newline Component.
        // Build the page by joining the Component list with a newline Component.
        Component page = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) page = page.append(Component.newline());
            page = page.append(lines.get(i));
        }

        bookMeta.pages(page);
        // Suppress the auto-italic decoration on book pages.
        bookMeta.setItemName("Minijuegos Espectral");
        book.setItemMeta(bookMeta);
        return book;
    }

    /**
     * Convenience: build the book and add it to {@code p}'s inventory.
     * Plays the datapack's {@code block.note_block.bit} cue on success.
     */
    public static void give(Player p, EspectralArcade plugin) {
        if (p == null) return;
        ItemStack book = build(plugin);
        var leftover = p.getInventory().addItem(book);
        if (!leftover.isEmpty()) {
            p.getWorld().dropItemNaturally(p.getLocation(), book);
        }
        p.playSound(p.getLocation(), "block.note_block.bit",
                org.bukkit.SoundCategory.MASTER, 1f, 1f);
    }

    /**
     * Drop any cached book templates. Round 3 has no cache, but the hook is
     * here so {@link EspectralArcade#onDisable()} can call it cleanly.
     */
    public static void clearCache() {
        // No cached state in round 3; reserved for future per-player templates.
    }
}
