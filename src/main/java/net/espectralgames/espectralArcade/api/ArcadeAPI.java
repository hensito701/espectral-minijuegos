package net.espectralgames.espectralArcade.api;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Static singleton façade exposing the Arcade plugin to other plugins.
 *
 * <p>Mirrors the convenience layer of {@code net.espectralgames.espectralUHC.api.*};
 * never call into a manager directly from external code — go through this façade.
 */
public final class ArcadeAPI {

    private ArcadeAPI() {}

    public static ArcadeManager manager() {
        return EspectralArcade.getPlugin().getManager();
    }

    public static GameSession session(@NotNull ArcadeGame g) {
        return EspectralArcade.getPlugin().getManager().session(g);
    }

    public static ArcadePlayer player(UUID uuid) {
        return EspectralArcade.getPlugin().getManager().players().stream()
                .filter(p -> p.uuid.equals(uuid))
                .findFirst()
                .orElse(null);
    }

    public static Collection<ArcadePlayer> players() {
        return EspectralArcade.getPlugin().getManager().players();
    }

    /**
     * Count players currently tagged with the given game's namespace (e.g. {@code "anvilstorm"}).
     */
    public static int totalPlayers(@NotNull ArcadeGame g) {
        int n = 0;
        for (ArcadePlayer p : players()) {
            if (p.hasTag(PlayerTag.fromNamespace(g.namespace()))) n++;
        }
        return n;
    }

    /**
     * Broadcast a localized message to everyone online (placeholder substitution via
     * {@link String#replace(CharSequence, CharSequence)} — keys take the form
     * {@code %key%}, e.g. {@code %user%}).
     */
    public static void broadcast(@NotNull ArcadeGame g, @NotNull String langKey, @NotNull Map<String, String> placeholders) {
        EspectralArcade plugin = EspectralArcade.getPlugin();
        String raw = plugin.getLangConfig().game(g, langKey);
        for (var e : placeholders.entrySet()) {
            raw = raw.replace("%" + e.getKey() + "%", e.getValue());
        }
        Component msg = MiniMessageBuilder.gamePrefix(g).append(MiniMessageBuilder.minimessage(raw));
        plugin.getServer().sendMessage(msg);
    }
}
