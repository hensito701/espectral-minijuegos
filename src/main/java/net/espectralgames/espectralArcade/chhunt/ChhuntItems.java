package net.espectralgames.espectralArcade.chhunt;

import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ColorableArmorMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.Base64;
import java.util.UUID;

/**
 * Per-side inventory / armor kits for Chicken Hunt.
 *
 * <p>Mirrors {@code chhunt:mechanics/items.mcfunction}:
 * <ul>
 *     <li>Chicken: player_head with encoded texture, white chest, red
 *         legs/boots, nether_wart weapon, two ability items.</li>
 *     <li>Hunter: dark-purple chest/legs/boots, iron_sword, two ability items.</li>
 * </ul>
 */
public final class ChhuntItems {

    /** Texture UUID extracted from the datapack {@code profile.id} field. */
    private static final UUID CHICKEN_TEXTURE_UUID = new UUID(-1328651643L, -842994094L);
    /** The four ints are [mostSigA, mostSigB, leastSigA, leastSigB] — packaged into the Bukkit UUID. */
    private static final String CHICKEN_TEXTURE_BASE64 =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYzNmZjM2OWVlZWNmZDhhNGEzNGNjNzY5YjNmYmFjZDRjMzE0OGQ5MThmNjExNzExNDhmOWUyMzQ2MTRjNjUzIn19fQ==";

    private static final double BASE_ATTACK_SPEED = 4.0;

    private ChhuntItems() {}

    /**
     * Give the chicken or hunter kit to every participant. Caller decides which
     * side by looking at the session's {@link GameSession#chickens} /
     * {@link GameSession#hunters} sets.
     */
    public static void giveKit(GameSession session, ArcadeManager mgr) {
        if (session == null || mgr == null) return;
        for (UUID id : session.chickens) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) giveChicken(p);
        }
        for (UUID id : session.hunters) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) giveHunter(p);
        }
    }

    // ---------------------------------------------------------------
    //  Chicken kit
    // ---------------------------------------------------------------

    private static void giveChicken(Player p) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        inv.setArmorContents(new ItemStack[4]);

        // Helmet: player_head with texture (UUID + base64 textures property).
        ItemStack head = makeChickenHead();
        inv.setHelmet(head);

        // Leather armor set.
        inv.setChestplate(makeLeather(Material.LEATHER_CHESTPLATE, 16777215));
        inv.setLeggings(makeLeather(Material.LEATHER_LEGGINGS, 15258177));
        inv.setBoots(makeLeather(Material.LEATHER_BOOTS, 15258177));

        // Hotbar: nether_wart weapon + 2 ability items.
        inv.setItem(0, makeNetherWartWeapon());
        inv.setItem(1, ChhuntAbilityItem.trampaPegajosa());
        inv.setItem(2, ChhuntAbilityItem.ojoPanico());
    }

    private static ItemStack makeChickenHead() {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = skull.getItemMeta();
        if (meta instanceof SkullMeta skullMeta) {
            try {
                org.bukkit.profile.PlayerProfile profile = Bukkit.createPlayerProfile(
                        CHICKEN_TEXTURE_UUID, "ChickenHunt");
                // TODO round 4: apply CHICKEN_TEXTURE_BASE64 textures property.
                //   The internal PlayerTextures API was reshuffled in Paper 1.21.11
                //   (no direct Property constructor reachable from getProperties()).
                skullMeta.setOwnerProfile(profile);
            } catch (Throwable ignored) {
                // Paper API mismatch in the rare case the profile API changes — head stays blank.
            }
            skull.setItemMeta(skullMeta);
        }
        return skull;
    }

    private static ItemStack makeLeather(Material mat, int rgb) {
        ItemStack is = new ItemStack(mat);
        ItemMeta meta = is.getItemMeta();
        if (meta instanceof LeatherArmorMeta leather) {
            leather.setColor(Color.fromRGB(rgb));
            leather.setUnbreakable(true);
            // Belt-and-braces: suppress default armor modifier (datapack sets amount:0).
            leather.addAttributeModifier(Attribute.ARMOR,
                    new AttributeModifier(UUID.randomUUID(), "armor", 0.0,
                            AttributeModifier.Operation.ADD_NUMBER, equipmentSlotFor(mat)));
            is.setItemMeta(leather);
        }
        return is;
    }

    private static EquipmentSlot equipmentSlotFor(Material mat) {
        return switch (mat) {
            case LEATHER_CHESTPLATE -> EquipmentSlot.CHEST;
            case LEATHER_LEGGINGS   -> EquipmentSlot.LEGS;
            case LEATHER_BOOTS      -> EquipmentSlot.FEET;
            default                 -> EquipmentSlot.HAND;
        };
    }

    private static ItemStack makeNetherWartWeapon() {
        ItemStack is = new ItemStack(Material.NETHER_WART);
        ItemMeta meta = is.getItemMeta();
        if (meta != null) {
            meta.setUnbreakable(true);
            meta.displayName(colorize("<b><red>Ataque de Espuela"));
            // No-italics lore.
            java.util.List<net.kyori.adventure.text.Component> lore = new java.util.ArrayList<>();
            lore.add(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage()
                    .deserialize("<gray>Tu último recurso.")
                    .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            meta.lore(lore);
            // Attribute modifiers (matches datapack amounts).
            meta.addAttributeModifier(Attribute.ATTACK_DAMAGE,
                    new AttributeModifier(UUID.randomUUID(), "attack_damage", 5.0,
                            AttributeModifier.Operation.ADD_NUMBER, EquipmentSlot.HAND));
            meta.addAttributeModifier(Attribute.ATTACK_SPEED,
                    new AttributeModifier(UUID.randomUUID(), "attack_speed", -3.0 - BASE_ATTACK_SPEED,
                            AttributeModifier.Operation.ADD_NUMBER, EquipmentSlot.HAND));
            is.setItemMeta(meta);
        }
        return is;
    }

    // ---------------------------------------------------------------
    //  Hunter kit
    // ---------------------------------------------------------------

    private static void giveHunter(Player p) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        inv.setArmorContents(new ItemStack[4]);

        inv.setChestplate(makeLeather(Material.LEATHER_CHESTPLATE, 8654031));
        inv.setLeggings(makeLeather(Material.LEATHER_LEGGINGS, 4143172));
        inv.setBoots(makeLeather(Material.LEATHER_BOOTS, 4143172));

        inv.setItem(0, makeHunterSword());
        inv.setItem(1, ChhuntAbilityItem.adrenalina());
        inv.setItem(2, ChhuntAbilityItem.iluminar());
    }

    private static ItemStack makeHunterSword() {
        ItemStack is = new ItemStack(Material.IRON_SWORD);
        ItemMeta meta = is.getItemMeta();
        if (meta != null) {
            meta.setUnbreakable(true);
            meta.displayName(colorize("<b><red>Cuchillo de Carnicero"));
            java.util.List<net.kyori.adventure.text.Component> lore = new java.util.ArrayList<>();
            lore.add(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage()
                    .deserialize("<gray>La verdad es que ahora mismo entraban unos muslitos de pollo.")
                    .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            meta.lore(lore);
            is.setItemMeta(meta);
        }
        return is;
    }

    // ---------------------------------------------------------------
    //  MiniMessage helpers
    // ---------------------------------------------------------------

    private static net.kyori.adventure.text.Component colorize(String mm) {
        return net.kyori.adventure.text.minimessage.MiniMessage.miniMessage()
                .deserialize(mm)
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false);
    }

    // ---------------------------------------------------------------
    //  Unused imports — kept for parity with the project's existing
    //  "belt-and-braces" ColorableArmorMeta approach; suppress warning.
    // ---------------------------------------------------------------
    @SuppressWarnings("unused")
    private static void touchUnused(ColorableArmorMeta ignored) { Base64.getEncoder(); }
}
