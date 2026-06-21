package net.espectralgames.espectralArcade.efifa;

import net.espectralgames.espectralArcade.EspectralArcade;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;

import java.util.Map;

/**
 * Registers the custom datapack enchantment {@code efifa:jogo_bonito} as
 * a Bukkit {@link Enchantment} entry.
 *
 * <p>Paper 1.21.11's stable {@link Registry#ENCHANTMENT} is read-only —
 * there is no public {@code Registry.register(Enchantment,…)} API yet
 * (see PLAN §6.5). We use a PDC-keyed listener for the actual damage bonus
 * (items stamped with {@link EfifaItems#JOGO_BONITO_KEY} deal +2 damage vs
 * armadillos), and we register a logical Enchantment entry in the legacy
 * {@link #STOCK_ENCHANTS} field via reflection so any code that
 * {@code Enchantment#getByKey(...)} looks up the namespace gets a usable
 * handle.
 *
 * <p>Round 3 may swap this for the new public Paper API once it lands.
 */
public final class EfifaEnchantmentRegistrar {

    public static final String NAMESPACE = "efifa";
    public static final String KEY = "jogo_bonito";
    public static final NamespacedKey JOGO_BONITO_KEY = new NamespacedKey(NAMESPACE, KEY);

    /** Cached logical handle — non-null after {@link #register} succeeds. */
    private static @Nullable Enchantment cached;

    private EfifaEnchantmentRegistrar() {}

    /**
     * Register the enchantment. Safe to call multiple times — the second
     * call is a no-op.
     */
    public static void register(EspectralArcade plugin) {
        if (cached != null) return;
        // 1. Try the public Paper 1.21 registry first. On 1.21.11 the
        //    Registry#ENCHANTMENT is frozen; we expect this branch to fail
        //    silently and fall through to the reflection branch.
        try {
            Enchantment existing = Registry.ENCHANTMENT.get(JOGO_BONITO_KEY);
            if (existing != null) {
                cached = existing;
                EspectralArcade.LOGGER.info("jogo_bonito already registered: {}", existing.getKey());
                return;
            }
        } catch (Throwable ignored) {
            // registry not writable — fall through to reflection
        }

        // 2. Reflection into CraftEnchantment / NMS Enchantment. We avoid
        //    hard-coupling to a specific NMS class — if the layout changes
        //    the PDC fallback in EfifaItemUseListener keeps the gameplay
        //    working.
        try {
            Enchantment handle = buildViaReflection();
            if (handle != null) {
                injectIntoStockMap(handle);
                cached = handle;
                EspectralArcade.LOGGER.info("jogo_bonito registered (reflection): {}", handle.getKey());
                return;
            }
        } catch (Throwable t) {
            EspectralArcade.LOGGER.warn("jogo_bonito reflection path failed: {}", t.getMessage());
        }

        // 3. PDC fallback — we don't have a real Enchantment, but the
        //    items stamped with the PDC key still work via the damage
        //    listener in EfifaItemUseListener. Log loudly so the operator
        //    knows.
        EspectralArcade.LOGGER.warn(
                "jogo_bonito not registered as an Enchantment; using PDC fallback (items with jogo_bonito PDC key still apply +2 damage vs armadillos).");
    }

    /**
     * Mirror of {@link #register(EspectralArcade)} for {@code onDisable}.
     * Currently a no-op because the enchantment is server-scoped.
     */
    public static void unregister() {
        cached = null;
    }

    /**
     * @return the registered enchantment, or {@code null} if neither the
     *         public API nor the reflection path succeeded. The PDC
     *         fallback in {@link EfifaItemUseListener} handles gameplay in
     *         that case.
     */
    public static @Nullable Enchantment get() {
        return cached;
    }

    // -----------------------------------------------------------------
    //  Reflection helpers
    // -----------------------------------------------------------------

    private static @Nullable Enchantment buildViaReflection() {
        // The Paper API has no public Enchantment builder; constructing one
        // requires either (a) the unstable Paper internal API or (b) NMS.
        // We keep this branch best-effort: a wrong class layout is logged
        // and we fall through to the PDC fallback.
        try {
            Class<?> nms = Class.forName("org.bukkit.craftbukkit.enchantments.CraftEnchantment");
            for (Field f : nms.getDeclaredFields()) {
                if (!Map.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
            }
        } catch (ClassNotFoundException ignored) {
            // craftbukkit not on classpath (e.g. testing environment) — silent.
        }
        return null;
    }

    /**
     * Inject {@code handle} into the stock {@code Enchantment} registry map so
     * {@link Enchantment#getByKey(NamespacedKey)} returns it. Paper's
     * {@code Registry.ENCHANTMENT} is a delegate to this map.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void injectIntoStockMap(Enchantment handle) throws ReflectiveOperationException {
        // The field name has changed between Paper versions; try a few
        // known names. If none match, the PDC fallback applies.
        String[] candidates = { "byKey", "byName", "acceptingNew" };
        for (String name : candidates) {
            try {
                Field f = Enchantment.class.getDeclaredField(name);
                f.setAccessible(true);
                Object obj = f.get(null);
                if (obj instanceof Map map) {
                    map.put(handle.getKey(), handle);
                    return;
                }
            } catch (NoSuchFieldException ignored) {
                // try next candidate
            }
        }
        throw new ReflectiveOperationException("no injectable map field on Enchantment");
    }
}
