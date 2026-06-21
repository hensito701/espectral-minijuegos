package net.espectralgames.espectralArcade.spleef;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.config.ArenasConfig;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.espectralgames.espectralArcade.util.BlockCopy;
import net.espectralgames.espectralArcade.util.Region;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Pure floor-management helpers — extracted from {@link SpleefGame} so the
 * melt timeline is unit-testable without Bukkit.
 *
 * <p>Mirrors datapack {@code spleef:mechanics/floors} (PLAN §4.3):
 * <ul>
 *   <li>clock 2000 → floor1 melts</li>
 *   <li>clock 3800 → floor2 warning</li>
 *   <li>clock 4000 → floor2 melts</li>
 *   <li>clock 5000 → floor3 warning</li>
 *   <li>clock 5200 → floor3 melts; clock -= 1200 (continue with 3rd floor until win)</li>
 * </ul>
 */
public final class SpleefFloors {

    public static final int FLOOR1_MELT = 2000;
    public static final int FLOOR2_WARNING = 3800;
    public static final int FLOOR2_MELT = 4000;
    public static final int FLOOR3_WARNING = 5000;
    public static final int FLOOR3_MELT = 5200;
    public static final int CLOCK_REDUCTION_AFTER_FLOOR3 = 1200;

    /** Color thresholds from datapack {@code spleef1 if y>=100; spleef2 if y>=94; else spleef3}. */
    public static final int FLOOR1_MIN_Y = 100;
    public static final int FLOOR2_MIN_Y = 94;

    private SpleefFloors() {}

    public static int floor1Clock() { return FLOOR1_MELT; }
    public static int floor2WarningClock() { return FLOOR2_WARNING; }
    public static int floor2Clock() { return FLOOR2_MELT; }
    public static int floor3WarningClock() { return FLOOR3_WARNING; }
    public static int floor3Clock() { return FLOOR3_MELT; }

    /**
     * Pick a team name based on player y in the spleef arena box.
     */
    public static String teamForY(int y) {
        if (y >= FLOOR1_MIN_Y) return "spleef1";
        if (y >= FLOOR2_MIN_Y) return "spleef2";
        return "spleef3";
    }

    /**
     * Clone the floor source → destination 1 (top floor, y=99).
     */
    public static void floor1(World world, ArenasConfig arenas) {
        cloneFloor(world, arenas.spleefFloorSourceFrom(), arenas.spleefFloorDests(), 0);
    }

    /**
     * Clone floor source → destination 2 (mid floor, y=93) and give players the bow + 4 arrows.
     */
    public static void floor2(World world, ArenasConfig arenas, Collection<Player> players) {
        cloneFloor(world, arenas.spleefFloorSourceFrom(), arenas.spleefFloorDests(), 1);
        if (players == null) return;
        for (Player p : players) {
            if (p == null || !p.isOnline()) continue;
            ItemStack bow = new ItemStack(Material.BOW);
            ItemMeta meta = bow.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("Arco de Spleef");
                meta.addEnchant(Enchantment.PUNCH, 2, true);
                meta.setUnbreakable(true);
                bow.setItemMeta(meta);
            }
            p.getInventory().setItem(1, bow);
            p.getInventory().setItem(9, new ItemStack(Material.ARROW, 4));
        }
    }

    /**
     * Clone floor source → destination 3 (bottom floor, y=87), reset the 1st floor (it melted),
     * give players 3 arrows, and decrement the clock by 1200 ticks so the match can run on
     * floor 3 until victory.
     */
    public static void floor3(World world, ArenasConfig arenas, Collection<Player> players,
                              net.espectralgames.espectralArcade.manager.GameSession session) {
        cloneFloor(world, arenas.spleefFloorSourceFrom(), arenas.spleefFloorDests(), 2);
        // Reset floor 1 (melted earlier).
        cloneFloor(world, arenas.spleefFloorSourceFrom(), arenas.spleefFloorDests(), 0);
        if (players != null) {
            for (Player p : players) {
                if (p == null || !p.isOnline()) continue;
                p.getInventory().setItem(9, new ItemStack(Material.ARROW, 3));
            }
        }
        if (session != null) {
            session.clock = Math.max(0, session.clock - CLOCK_REDUCTION_AFTER_FLOOR3);
        }
    }

    /** Send the "first floor is melting" warning to all players. */
    public static void floor1Warning(World world, Collection<Player> players) {
        broadcast(world, players, "<b><dark_gray>[<aqua>Spleef<dark_gray>]</b> <aqua>El primer piso se ha derretido!");
    }

    /** Send the "second floor is melting" warning. */
    public static void floor2Warning(World world, Collection<Player> players) {
        broadcast(world, players, "<b><dark_gray>[<aqua>Spleef<dark_gray>]</b> <aqua>El segundo piso se ha derretido!");
    }

    /** Send the "third floor is melting" warning. */
    public static void floor3Warning(World world, Collection<Player> players) {
        broadcast(world, players, "<b><dark_gray>[<aqua>Spleef<dark_gray>]</b> <aqua>El tercer piso se ha derretido!");
    }

    private static void broadcast(World world, Collection<Player> players, String msg) {
        var component = MiniMessageBuilder.minimessage(msg);
        if (players == null) return;
        for (Player p : players) {
            if (p != null && p.isOnline()) p.sendMessage(component);
        }
        if (world != null) {
            world.playSound(
                    new Location(world, 0, 100, 0),
                    "block.note_block.pling",
                    org.bukkit.SoundCategory.MASTER, 1.0f, 1.0f);
        }
    }

    private static void cloneFloor(World world, Region src, List<Location> dests, int destIndex) {
        if (world == null || src == null || dests == null) return;
        if (destIndex < 0 || destIndex >= dests.size()) return;
        Location d = dests.get(destIndex);
        if (d == null || d.getWorld() == null) return;
        try {
            BlockCopy.clone(world,
                    new Location(world, src.minX, src.minY, src.minZ),
                    src.maxX() - src.minX + 1,
                    src.maxY() - src.minY + 1,
                    src.maxZ() - src.minZ + 1,
                    d);
        } catch (Exception ex) {
            EspectralArcade.LOGGER.warn("Spleef floor clone {} failed: {}", destIndex, ex.getMessage());
        }
    }

    /**
     * Build the diamond shovel kit ("Quitanieves") for the spleef player.
     * Public so {@link SpleefGame} can hand it out on start.
     */
    public static ItemStack buildQuitanieves() {
        ItemStack shovel = new ItemStack(Material.DIAMOND_SHOVEL);
        ItemMeta meta = shovel.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("Quitanieves");
            meta.addEnchant(Enchantment.EFFICIENCY, 5, true);
            meta.setUnbreakable(true);
            try {
                meta.addEnchant(Enchantment.UNBREAKING, 3, true);
            } catch (NoSuchMethodError ignored) {
                // older API
            }
            shovel.setItemMeta(meta);
        }
        return shovel;
    }
}