package net.espectralgames.espectralArcade.chhunt;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Behaviour for the four Chicken Hunt ability items.
 *
 * <p>{@link #onConsume(Player, ItemStack, GameSession, ArcadeManager)} is the
 * single entry point — the {@code PlayerItemConsumeEvent} listener (registered
 * elsewhere in round 3) routes any item with one of the chhunt PDC keys here.
 *
 * <p>Mirrors {@code chhunt:mechanics/trampa_pegajosa}, {@code ojo_panico},
 * {@code adrenalina}, {@code iluminar}.
 */
public final class ChhuntAbilities {

    private ChhuntAbilities() {}

    /**
     * Apply the ability represented by {@code is} for {@code p}.
     * No-op if the item isn't a chhunt ability or the clock isn't on.
     */
    public static void onConsume(Player p, ItemStack is) {
        if (p == null || is == null) return;
        EspectralArcade plugin = EspectralArcade.getPlugin();
        if (plugin == null) return;
        ArcadeManager mgr = plugin.getManager();
        if (mgr == null) return;
        GameSession session = mgr.session(ArcadeGame.CHHUNT);
        if (session == null || !session.clockOn) return;

        if (ChhuntAbilityItem.matches(is, ChhuntAbilityItem.PDC_KEY_TRAMPA)) {
            trampaPegajosa(p, mgr);
            p.getInventory().removeItem(new ItemStack(Material.HONEYCOMB, 1));
        } else if (ChhuntAbilityItem.matches(is, ChhuntAbilityItem.PDC_KEY_OJO)) {
            ojoPanico(p, mgr);
            p.getInventory().removeItem(new ItemStack(Material.CYAN_DYE, 1));
        } else if (ChhuntAbilityItem.matches(is, ChhuntAbilityItem.PDC_KEY_ADREN)) {
            adrenalina(p, mgr);
            p.getInventory().removeItem(new ItemStack(Material.SUGAR, 1));
        } else if (ChhuntAbilityItem.matches(is, ChhuntAbilityItem.PDC_KEY_ILUMI)) {
            iluminar(p, session, mgr);
            p.getInventory().removeItem(new ItemStack(Material.BLAZE_POWDER, 1));
        }
    }

    // ---------------------------------------------------------------
    //  Trampa Pegajosa — slowness IV 3s on hunters within 8 blocks.
    // ---------------------------------------------------------------
    private static void trampaPegajosa(Player self, ArcadeManager mgr) {
        List<Player> hunters = onlineTaggedHunters(mgr);
        SlownessApply affected = new SlownessApply();
        for (Player hunter : hunters) {
            if (hunter.getWorld() != self.getWorld()) continue;
            if (hunter.getLocation().distanceSquared(self.getLocation()) > 64.0) continue;
            hunter.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 3 * 20, 3, true, true, true));
            hunter.playSound(hunter.getLocation(), Sound.BLOCK_HONEY_BLOCK_FALL, 2.0f, 1.0f);
            // Particle block{honey_block} at the hunter (~ y+1.2).
            hunter.getWorld().spawnParticle(Particle.BLOCK,
                    hunter.getLocation().add(0, 1.2, 0), 40, 0.3, 0.5, 0.3, 0.1,
                    org.bukkit.Bukkit.createBlockData(org.bukkit.Material.HONEY_BLOCK));
            affected.add(hunter.getUniqueId());
        }
        self.playSound(self.getLocation(), Sound.BLOCK_HONEY_BLOCK_FALL, 2.0f, 1.0f);
        if (affected.size() == 0) {
            self.sendMessage("§7[§5Chicken Hunt§7] §fNo había cazadores cerca.");
        }
    }

    // ---------------------------------------------------------------
    //  Ojo del Pánico — TP nearest hunter to farthest + speed II + heal.
    // ---------------------------------------------------------------
    private static void ojoPanico(Player self, ArcadeManager mgr) {
        List<Player> hunters = onlineTaggedHunters(mgr);
        if (hunters.isEmpty()) return;

        Player nearest = null;
        double nearestDistSq = Double.MAX_VALUE;
        Player farthest = null;
        double farthestDistSq = -1.0;

        for (Player h : hunters) {
            if (h.getWorld() != self.getWorld()) continue;
            double d = h.getLocation().distanceSquared(self.getLocation());
            if (d < nearestDistSq) {
                nearestDistSq = d;
                nearest = h;
            }
            if (d > farthestDistSq) {
                farthestDistSq = d;
                farthest = h;
            }
        }
        if (nearest == null || farthest == null) return;

        // Apply TP via the nearest's teleport so the action is auditable.
        if (nearest != farthest) {
            nearest.teleportAsync(farthest.getLocation());
        }
        // Speed II for 10s + instant_health 1 (datapack lines 1–2).
        nearest.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 10 * 20, 1, true, true, true));
        nearest.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_HEALTH, 1, 9, true, true, true));

        // Sound + particle at the TP destination.
        nearest.getWorld().playSound(farthest.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
        try {
            farthest.getWorld().spawnParticle(Particle.REVERSE_PORTAL,
                    farthest.getLocation().add(0, 1, 0), 30, 0.1, 0.1, 0.1, 1.0);
        } catch (NoSuchMethodError ignored) {
            farthest.getWorld().spawnParticle(Particle.PORTAL,
                    farthest.getLocation().add(0, 1, 0), 30, 0.1, 0.1, 0.1, 1.0);
        }
    }

    // ---------------------------------------------------------------
    //  Adrenalina — speed II 5s on hunters within 5 blocks.
    // ---------------------------------------------------------------
    private static void adrenalina(Player self, ArcadeManager mgr) {
        List<Player> hunters = onlineTaggedHunters(mgr);
        int affected = 0;
        for (Player hunter : hunters) {
            if (hunter.getWorld() != self.getWorld()) continue;
            if (hunter.getLocation().distanceSquared(self.getLocation()) > 25.0) continue;
            hunter.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 5 * 20, 1, true, true, true));
            affected++;
        }
        self.getWorld().playSound(self.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 1.0f, 1.0f);
        if (affected == 0) {
            self.sendMessage("§7[§5Chicken Hunt§7] §fNo había cazadores cerca.");
        }
    }

    // ---------------------------------------------------------------
    //  Iluminar — glowing 6s for everyone with tag=chhunt; 4 HP damage to hunters.
    // ---------------------------------------------------------------
    private static void iluminar(Player self, GameSession session, ArcadeManager mgr) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getWorld() != self.getWorld()) continue;
            ArcadePlayer ap = mgr.player(p.getUniqueId());
            if (ap == null || !ap.hasTag(PlayerTag.CHHUNT)) continue;
            p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 6 * 20, 0, true, true, true));
        }
        // Damage 4 HP to hunters.
        for (Player hunter : onlineTaggedHunters(mgr)) {
            if (hunter.getWorld() == self.getWorld()) {
                hunter.damage(4.0, self);
            }
        }
        self.getWorld().playSound(self.getLocation(), Sound.BLOCK_BELL_RESONATE, 2.0f, 1.5f);
    }

    // ---------------------------------------------------------------
    //  Internals
    // ---------------------------------------------------------------

    private static List<Player> onlineTaggedHunters(ArcadeManager mgr) {
        java.util.ArrayList<Player> out = new java.util.ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            ArcadePlayer ap = mgr.player(p.getUniqueId());
            if (ap != null && ap.hasTag(PlayerTag.CH_HUNTER)) {
                out.add(p);
            }
        }
        return out;
    }

    /** Tiny mutable set for the slow-player accounting. */
    private static final class SlownessApply {
        private final Set<UUID> ids = new HashSet<>();
        void add(UUID id) { ids.add(id); }
        int size() { return ids.size(); }
    }

    /** Unused import-touch helper so the editor doesn't prune PlayerInventory. */
    @SuppressWarnings("unused")
    private static void touchUnused(PlayerInventory inv, PlayerItemConsumeEvent ev) { /* no-op */ }

    /** Forward-decl import so the editor keeps the ArcadePlayer FQCN visible. */
    private static final Class<?> ArcadePlayer = net.espectralgames.espectralArcade.api.ArcadePlayer.class;
}
