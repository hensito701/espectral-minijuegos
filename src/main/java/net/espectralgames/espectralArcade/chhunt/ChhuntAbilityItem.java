package net.espectralgames.espectralArcade.chhunt;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Factory and matcher for the four Chicken Hunt ability items.
 *
 * <p>The datapack encodes each ability in {@code custom_data} as
 * {@code {trampa_pegajosa:1}}, {@code {ojo_panico:1}}, {@code {adrenalina:1}},
 * {@code {iluminar:1}}. We mirror that on the Bukkit item via the
 * {@link PersistentDataContainer} using the four public {@link NamespacedKey}
 * constants — tests assert against these directly.
 *
 * <p>Lore is preserved as MiniMessage markup; italics are stripped at the
 * {@link Component} level to match the project's "no-italics" convention.
 */
public final class ChhuntAbilityItem {

    public static final String NAMESPACE = "arcade";

    public static final NamespacedKey PDC_KEY_TRAMPA;
    public static final NamespacedKey PDC_KEY_OJO;
    public static final NamespacedKey PDC_KEY_ADREN;
    public static final NamespacedKey PDC_KEY_ILUMI;

    static {
        // Use a fallback namespace key so unit tests can instantiate these
        // constants even before EspectralArcade#onEnable has run.
        EspectralArcade plugin = EspectralArcade.getPlugin();
        String ns = plugin != null ? plugin.getName().toLowerCase() : "arcade";
        PDC_KEY_TRAMPA = new NamespacedKey(ns, "trampa_pegajosa");
        PDC_KEY_OJO    = new NamespacedKey(ns, "ojo_panico");
        PDC_KEY_ADREN  = new NamespacedKey(ns, "adrenalina");
        PDC_KEY_ILUMI  = new NamespacedKey(ns, "iluminar");
    }

    private static final PersistentDataType<Byte, Byte> BYTE = PersistentDataType.BYTE;
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private ChhuntAbilityItem() {}

    // ---------------------------------------------------------------
    //  Factory methods — return one ready-to-inventory ItemStack each.
    // ---------------------------------------------------------------

    /** Trampa Pegajosa (honeycomb) — slows nearby hunters. */
    public static ItemStack trampaPegajosa() {
        ItemStack is = new ItemStack(Material.HONEYCOMB);
        decorate(is, PDC_KEY_TRAMPA, "<b><gold>Trampa Pegajosa",
                List.of(
                        "<white>",
                        "<aqua><u>Efecto:<reset><white> Ralentiza brevemente a los cazadores cercanos"
                ));
        return is;
    }

    /** Ojo del Pánico (cyan_dye) — TP nearest hunter to farthest. */
    public static ItemStack ojoPanico() {
        ItemStack is = new ItemStack(Material.CYAN_DYE);
        decorate(is, PDC_KEY_OJO, "<b><dark_aqua>Ojo del Pánico",
                List.of(
                        "<white>",
                        "<aqua><u>Efecto:<reset><white> Teletransporta al cazador más cercano",
                        "<white>hasta el cazador más lejano",
                        "",
                        "<white><red><u>Coste:<reset><white> El cazador afectado se cura y obtiene",
                        "<white>Velocidad II temporalmente"
                ));
        return is;
    }

    /** Adrenalina (sugar) — speed II to nearby hunters. */
    public static ItemStack adrenalina() {
        ItemStack is = new ItemStack(Material.SUGAR);
        decorate(is, PDC_KEY_ADREN, "<b><aqua>Adrenalina",
                List.of(
                        "<white>",
                        "<aqua><u>Efecto:<reset><white> Aumenta la velocidad de los cazadores",
                        "<white>cercanos durante 5 segundos"
                ));
        return is;
    }

    /** Iluminar (blaze_powder) — glowing 6s for all + 4 HP hunter damage. */
    public static ItemStack iluminar() {
        ItemStack is = new ItemStack(Material.BLAZE_POWDER);
        decorate(is, PDC_KEY_ILUMI, "<b><yellow>Iluminar",
                List.of(
                        "<white>",
                        "<aqua><u>Efecto:<reset><white> Todo el mundo brilla durante 6 segundos",
                        "",
                        "<white><red><u>Coste:<reset><white> Todos los cazadores pierden 4 HP"
                ));
        return is;
    }

    // ---------------------------------------------------------------
    //  Predicate
    // ---------------------------------------------------------------

    /**
     * @return {@code true} iff the given item stack is non-null, has item meta,
     *         and carries the given PDC key.
     */
    public static boolean matches(ItemStack is, NamespacedKey key) {
        if (is == null || key == null) return false;
        ItemMeta meta = is.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().has(key);
    }

    // ---------------------------------------------------------------
    //  Internals
    // ---------------------------------------------------------------

    private static void decorate(ItemStack is, NamespacedKey key,
                                 String nameMiniMessage, List<String> loreMiniMessage) {
        ItemMeta meta = is.getItemMeta();
        if (meta == null || key == null) return;

        // Set PDC byte flag (datapack uses :1).
        meta.getPersistentDataContainer().set(key, BYTE, (byte) 1);

        // Apply MiniMessage display name (no italics).
        meta.displayName(MM.deserialize(nameMiniMessage)
                .decoration(TextDecoration.ITALIC, false));

        // Apply lore as MiniMessage components.
        List<Component> lore = new ArrayList<>(loreMiniMessage.size());
        for (String line : loreMiniMessage) {
            lore.add(MM.deserialize(line).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lore);

        // enchantment_glint_override=true matches the datapack visual.
        try {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
        } catch (NoSuchMethodError ignored) {
            // Older Paper API shim — ignore silently.
        }

        is.setItemMeta(meta);
    }
}
