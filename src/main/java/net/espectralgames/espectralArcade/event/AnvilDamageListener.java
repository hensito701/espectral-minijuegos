package net.espectralgames.espectralArcade.event;

import net.espectralgames.espectralArcade.EspectralArcade;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Applies the {@code 10f} {@code FallHurtAmount} datapack value to anvils
 * spawned by {@code AnvilstormRain}, since Paper 1.21 does not expose
 * {@code FallingBlock#setHurtAmount}.
 *
 * <p>The {@code anvilstorm} package writes PDC {@code arcade:anvil_damage}
 * with the damage value; on {@link EntityChangeBlockEvent} (the moment the
 * anvil lands) we find the closest player within 1.5 blocks and apply the
 * damage directly, then clear the PDC so it doesn't fire again on a
 * subsequent physics tick.
 */
public final class AnvilDamageListener implements Listener {

    /** PDC key written by AnvilstormRain when an anvil is spawned. */
    public static final NamespacedKey PDC_ANVIL_DAMAGE =
            new NamespacedKey("espectralarcade", "anvil_damage");

    private static final double RADIUS = 1.5;

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent e) {
        Entity ent = e.getEntity();
        if (!(ent instanceof FallingBlock fb)) return;
        PersistentDataContainer pdc = ent.getPersistentDataContainer();
        Double dmg = pdc.get(PDC_ANVIL_DAMAGE, PersistentDataType.DOUBLE);
        if (dmg == null) return;

        Player victim = closestPlayer(ent.getLocation(), RADIUS);
        if (victim != null) {
            victim.damage(dmg, fb);
        }
        // Always remove the PDC so a re-tick doesn't double-damage.
        pdc.remove(PDC_ANVIL_DAMAGE);
    }

    /**
     * Backup path: when the falling-block lands on top of a player, Paper
     * also fires {@link EntityDamageByEntityEvent}. We re-check PDC here so
     * an anvil damaging a player directly still gets the right damage value.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof FallingBlock fb)) return;
        PersistentDataContainer pdc = fb.getPersistentDataContainer();
        Double dmg = pdc.get(PDC_ANVIL_DAMAGE, PersistentDataType.DOUBLE);
        if (dmg == null) return;
        // Override the (likely 0) vanilla fall damage with the datapack value.
        e.setDamage(dmg);
    }

    private static Player closestPlayer(Location loc, double radius) {
        if (loc == null || loc.getWorld() == null) return null;
        double best = radius * radius;
        Player hit = null;
        for (Player p : loc.getWorld().getPlayers()) {
            if (!p.getWorld().equals(loc.getWorld())) continue;
            double d = p.getLocation().distanceSquared(loc);
            if (d <= best) {
                best = d;
                hit = p;
            }
        }
        return hit;
    }
}
