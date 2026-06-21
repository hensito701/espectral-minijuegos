package net.espectralgames.espectralArcade.efifa;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Armadillo;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Spawning and per-frame helpers for the eFIFA ball — an {@link Armadillo}
 * tagged {@code balon}, with heavy knockback resistance, 500 HP, zero
 * movement speed, and a passive regen x10 + glowing that lasts forever.
 *
 * <p>Mirrors the datapack's
 * <pre>
 *   summon armadillo ~ ~ ~ {Tags:["balon"],Attributes:[...],ActiveEffects:[...]}
 * </pre>
 */
public final class EfifaBall {

    public static final String BALON_TAG = "balon";

    /** PDC key used by {@link EfifaGame#tick} to track stationary bobbers. */
    public static final NamespacedKey BOBBER_STILL_KEY =
            new NamespacedKey(EspectralArcade.getPlugin(), "efifa_bobber_still_tick");

    private EfifaBall() {}

    /**
     * Spawn a fully-wired ball at {@code at} in world {@code w}.
     */
    public static Armadillo summonBall(World w, Location at) {
        return w.spawn(at, Armadillo.class, a -> {
            a.setPersistent(true);
            a.setRemoveWhenFarAway(false);
            a.addScoreboardTag(BALON_TAG);
            a.customName(MiniMessage.miniMessage().deserialize("<b><gray>balon</gray></b>"));
            a.setCustomNameVisible(false);
            // attributes
            AttributeInstance kb = a.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
            if (kb != null) kb.setBaseValue(10.0d);
            AttributeInstance hp = a.getAttribute(Attribute.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(500.0d);
            AttributeInstance ms = a.getAttribute(Attribute.MOVEMENT_SPEED);
            if (ms != null) ms.setBaseValue(0.0d);
            // active effects
            a.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION,
                    Integer.MAX_VALUE, 9, true, false, false));
            a.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING,
                    Integer.MAX_VALUE, 0, true, false, false));
        });
    }

    /**
     * Pure-function goal-line check: returns {@code true} when {@code ball} is
     * within {@code tolerance} blocks of {@code goal} on the X and Z axes.
     *
     * <p>Extracted from {@link EfifaGame#tick} so the predicate can be unit-tested
     * without spinning up a server.
     */
    public static boolean isAtGoal(Entity ball, org.bukkit.Location goal, double tolerance) {
        if (ball == null || goal == null) return false;
        Location bl = ball.getLocation();
        return Math.abs(bl.getX() - goal.getX()) <= tolerance
                && Math.abs(bl.getZ() - goal.getZ()) <= tolerance;
    }

    /**
     * @return the {@link NamespacedKey} used to record when a fishing-rod
     *         bobber first went stationary — used by {@link EfifaGame#tick}'s
     *         bobber-cleanup pass.
     */
    public static NamespacedKey bobberStillKey() {
        return BOBBER_STILL_KEY;
    }

    /**
     * Convenience for tests / round 3 wiring.
     */
    public static PersistentDataType<Long, Long> bobberStillType() {
        return PersistentDataType.LONG;
    }

    /** Convenience name component for tellraw / titles. */
    public static Component displayName() {
        return MiniMessage.miniMessage().deserialize("<b><gray>balón</gray></b>");
    }
}
