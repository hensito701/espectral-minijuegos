package net.espectralgames.espectralArcade.sumo;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.espectralgames.espectralArcade.util.SoundUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.UUID;

/**
 * Pure upgrade-logic helpers — extracted from {@link SumoGame} so the
 * 4-timed-upgrade schedule is unit-testable without Bukkit.
 *
 * <p>Mirrors the datapack {@code sumo:mechanics/upgrade} (PLAN §4.4):
 * <ul>
 *   <li>clock 1..399 → {@link Material#STICK} (knockback 2, sharpness 1)</li>
 *   <li>clock 400..799 → {@link Material#BAMBOO} (knockback 3, sharpness 1)</li>
 *   <li>clock 800..1199 → {@link Material#BLAZE_ROD} (knockback 4, sharpness 1)</li>
 *   <li>clock 1200+ → {@link Material#BREEZE_ROD} (knockback 5, sharpness 1)</li>
 * </ul>
 */
public final class SumoUpgrades {

    public static final int UPGRADE_BAMBOO_CLOCK = 400;
    public static final int UPGRADE_BLAZE_ROD_CLOCK = 800;
    public static final int UPGRADE_BREEZE_ROD_CLOCK = 1200;

    public static final int KNOCKBACK_STICK = 2;
    public static final int KNOCKBACK_BAMBOO = 3;
    public static final int KNOCKBACK_BLAZE_ROD = 4;
    public static final int KNOCKBACK_BREEZE_ROD = 5;

    public static final int SHARPNESS_ALL = 1;

    public static final String NAME_STICK = "Palo de Sumo";
    public static final String NAME_BAMBOO = "Bambú de Sumo";
    public static final String NAME_BLAZE_ROD = "Varilla de Blaze";
    public static final String NAME_BREEZE_ROD = "Varilla de Breeze";

    /** Hotbar slot the upgrade weapon is forced into. */
    public static final int HOTBAR_SLOT_WEAPON = 0;

    private SumoUpgrades() {}

    /**
     * Resolve the {@link Material} for the upgrade active at the given clock tick.
     */
    public static Material chooseUpgradeForClock(int clock) {
        if (clock >= UPGRADE_BREEZE_ROD_CLOCK) return Material.BREEZE_ROD;
        if (clock >= UPGRADE_BLAZE_ROD_CLOCK)  return Material.BLAZE_ROD;
        if (clock >= UPGRADE_BAMBOO_CLOCK)    return Material.BAMBOO;
        return Material.STICK;
    }

    /** Knockback level for the given clock. */
    public static int knockbackForClock(int clock) {
        if (clock >= UPGRADE_BREEZE_ROD_CLOCK) return KNOCKBACK_BREEZE_ROD;
        if (clock >= UPGRADE_BLAZE_ROD_CLOCK)  return KNOCKBACK_BLAZE_ROD;
        if (clock >= UPGRADE_BAMBOO_CLOCK)    return KNOCKBACK_BAMBOO;
        return KNOCKBACK_STICK;
    }

    /** Sharpness level (constant 1 across all upgrades). */
    public static int sharpnessForClock(int clock) {
        return SHARPNESS_ALL;
    }

    /** Display name for the upgrade at {@code clock}. */
    public static String displayNameForClock(int clock) {
        if (clock >= UPGRADE_BREEZE_ROD_CLOCK) return NAME_BREEZE_ROD;
        if (clock >= UPGRADE_BLAZE_ROD_CLOCK)  return NAME_BLAZE_ROD;
        if (clock >= UPGRADE_BAMBOO_CLOCK)    return NAME_BAMBOO;
        return NAME_STICK;
    }

    /**
     * Whether the {@code clock} value is exactly the "upgrade just fired" tick
     * — used by {@link #applyUpgrade} to play sound + tellraw.
     */
    public static boolean isUpgradeAnnouncement(int clock) {
        return clock == UPGRADE_BAMBOO_CLOCK
                || clock == UPGRADE_BLAZE_ROD_CLOCK
                || clock == UPGRADE_BREEZE_ROD_CLOCK;
    }

    /**
     * Build the upgrade {@link ItemStack} for {@code clock}: the resolved material,
     * with display name + knockback + sharpness enchantments.
     */
    public static ItemStack buildUpgradeItem(int clock) {
        Material mat = chooseUpgradeForClock(clock);
        int kb = knockbackForClock(clock);
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(displayNameForClock(clock));
            meta.addEnchant(Enchantment.KNOCKBACK, kb, true);
            meta.addEnchant(Enchantment.SHARPNESS, sharpnessForClock(clock), true);
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * Apply the upgrade item to every sumo participant for the current {@code clock}.
     * On the exact upgrade ticks (400 / 800 / 1200), play {@code block.note_block.bit}
     * and broadcast a tellraw announcement.
     */
    public static void applyUpgrade(GameSession session, ArcadeManager mgr) {
        if (session == null || mgr == null) return;
        int clock = session.clock;
        ItemStack item = buildUpgradeItem(clock);

        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) continue;
            p.getInventory().setItem(HOTBAR_SLOT_WEAPON, item);
        }

        if (isUpgradeAnnouncement(clock)) {
            String label = displayNameForClock(clock);
            String raw = "<b><dark_gray>[<gold>Sumo<dark_gray>]</b> <yellow>Mejora: <green>"
                    + label;
            for (UUID id : session.players.keySet()) {
                Player p = Bukkit.getPlayer(id);
                if (p == null || !p.isOnline()) continue;
                p.sendMessage(MiniMessageBuilder.minimessage(raw));
                SoundUtils.play(p, "block.note_block.bit", 1.0f, 1.0f);
            }
            EspectralArcade.LOGGER.info("Sumo upgrade fired at clock={}: {}", clock, label);
        }
    }
}