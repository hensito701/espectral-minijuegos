package net.espectralgames.espectralArcade.util;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.config.LangConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;

/**
 * MiniMessage builder mirroring UHC's {@code TextBuilder}. All chat sent by the
 * plugin flows through here so the global "no italics" + prefix conventions are
 * applied uniformly.
 */
public final class MiniMessageBuilder {

    private static final String FALLBACK_PREFIX = "<dark_gray>[<aqua>Arcade<dark_gray>] <gray>➤ ";

    private MiniMessageBuilder() {}

    /**
     * Parse MiniMessage markup into a {@link Component} with italics stripped.
     * Mirrors {@code TextBuilder#minimessage} in the UHC plugin.
     */
    public static Component minimessage(String s) {
        return MiniMessage.miniMessage().deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    /**
     * Global plugin prefix from {@code arcade.prefix} in {@code lang.yml}.
     */
    public static Component prefix() {
        LangConfig lang = EspectralArcade.getPlugin().getLangConfig();
        String raw = lang.get("arcade.prefix");
        if (raw == null || raw.isBlank()) {
            return minimessage(FALLBACK_PREFIX);
        }
        return minimessage(raw);
    }

    /**
     * Per-game prefix from {@code arcade.<ns>.prefix}, falling back to the
     * global prefix if no per-game override exists.
     */
    public static Component gamePrefix(ArcadeGame g) {
        LangConfig lang = EspectralArcade.getPlugin().getLangConfig();
        String raw = lang.get("arcade." + g.namespace() + ".prefix");
        if (raw == null || raw.isBlank()) {
            return prefix();
        }
        return minimessage(raw);
    }
}
