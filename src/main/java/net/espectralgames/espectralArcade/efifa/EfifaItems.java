package net.espectralgames.espectralArcade.efifa;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.List;

/**
 * Per-player eFIFA kit: three golden pickaxes (Regate, Pase, Tiro) with the
 * custom {@code efifa:jogo_bonito} enchantment and progressively higher
 * {@code knockback}, plus the {@code Gancho} fishing rod in the offhand.
 *
 * <p>Mirrors the datapack's {@code efifa:items} / {@code efifa:kit} functions.
 * The enchantment itself is registered by {@link EfifaEnchantmentRegistrar};
 * the items also stamp a PDC key for the round-3 listener to apply the
 * +2 damage bonus vs armadillos.
 */
public final class EfifaItems {

    public static final int SLOT_REGATE = 0;
    public static final int SLOT_PASE   = 1;
    public static final int SLOT_TIRO   = 2;

    /** PDC key for the jogo_bonito enchantment level (used by the damage listener). */
    public static final NamespacedKey JOGO_BONITO_KEY =
            new NamespacedKey(EspectralArcade.getPlugin(), "jogo_bonito");

    private EfifaItems() {}

    /**
     * Build the eFIFA kit for {@code ap} and apply it to their inventory.
     */
    public static void giveKit(GameSession session, ArcadeManager mgr, ArcadePlayer ap) {
        if (ap == null) return;
        Player p = org.bukkit.Bukkit.getPlayer(ap.uuid);
        if (p == null) return;

        p.getInventory().setItem(SLOT_REGATE, buildRegate());
        p.getInventory().setItem(SLOT_PASE,   buildPase());
        p.getInventory().setItem(SLOT_TIRO,   buildTiro());
        p.getInventory().setItemInOffHand(buildGancho());
    }

    // -----------------------------------------------------------------
    //  Pure predicate — exposed for unit tests
    // -----------------------------------------------------------------

    /**
     * @return the {@link Material} expected in the given hotbar slot.
     *         Slots 0/1/2 all map to {@link Material#GOLDEN_PICKAXE}.
     */
    public static Material materialForHotbar(int slot) {
        return switch (slot) {
            case SLOT_REGATE, SLOT_PASE, SLOT_TIRO -> Material.GOLDEN_PICKAXE;
            default -> Material.AIR;
        };
    }

    // -----------------------------------------------------------------
    //  Item builders
    // -----------------------------------------------------------------

    private static ItemStack buildRegate() {
        return makePickaxe("<b><yellow>Regate</yellow></b>",
                "chainmail_boots", List.of("jogo_bonito:1", "knockback:1"));
    }

    private static ItemStack buildPase() {
        return makePickaxe("<b><gold>Pase</gold></b>",
                "golden_boots", List.of("jogo_bonito:1", "knockback:2"));
    }

    private static ItemStack buildTiro() {
        return makePickaxe("<b><red>Tiro</red></b>",
                "diamond_boots", List.of("jogo_bonito:1", "knockback:3"));
    }

    private static ItemStack buildGancho() {
        ItemStack rod = new ItemStack(Material.FISHING_ROD);
        ItemMeta meta = rod.getItemMeta();
        if (meta != null) {
            if (meta instanceof Damageable d) {
                d.setDamage(45);
            }
            meta.setCustomModelData(0); // tripwire_hook item_model — Paper's setItemModel is preferred
            try {
                meta.setItemModel(new NamespacedKey("minecraft", "tripwire_hook"));
            } catch (NoSuchMethodError | NoClassDefFoundError ignored) {
                // Older Paper builds without setItemModel — leave the custom model data only.
            }
            meta.displayName(MiniMessage.miniMessage().deserialize(
                    "<aqua>Gancho <gray>(click der.)</gray></aqua>"));
            meta.lore(List.of(MiniMessage.miniMessage().deserialize(
                    "<gray>Este gancho solo lo tiene la gente fachera</gray>")));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            // PDC for downstream jogo_bonito damage hook
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(JOGO_BONITO_KEY, PersistentDataType.INTEGER, 1);
            rod.setItemMeta(meta);
        }
        return rod;
    }

    /**
     * @param enchantments  each entry is "{id}:{level}" — both stock and custom
     */
    private static ItemStack makePickaxe(String nameMiniMessage, String itemModel,
                                        List<String> enchantments) {
        ItemStack item = new ItemStack(Material.GOLDEN_PICKAXE);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        meta.displayName(MiniMessage.miniMessage().deserialize(nameMiniMessage));
        // Item model: chainmail_boots / golden_boots / diamond_boots (1.21.11 item_model)
        try {
            meta.setItemModel(new NamespacedKey("minecraft", itemModel));
        } catch (NoSuchMethodError | NoClassDefFoundError ignored) {
            // Fallback for older Paper API — leave without item_model.
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        for (String e : enchantments) {
            String[] kv = e.split(":");
            if (kv.length != 2) continue;
            int level;
            try { level = Integer.parseInt(kv[1]); } catch (NumberFormatException ex) { continue; }
            if ("jogo_bonito".equals(kv[0])) {
                // Stock API doesn't have the custom enchantment (handled by registrar);
                // stamp PDC so the damage listener can apply +2 vs armadillos.
                PersistentDataContainer pdc = meta.getPersistentDataContainer();
                pdc.set(JOGO_BONITO_KEY, PersistentDataType.INTEGER, level);
            } else if ("knockback".equals(kv[0])) {
                Enchantment stockKb = Enchantment.KNOCKBACK;
                meta.addEnchant(stockKb, level, true);
            }
        }
        item.setItemMeta(meta);
        return item;
    }
}
