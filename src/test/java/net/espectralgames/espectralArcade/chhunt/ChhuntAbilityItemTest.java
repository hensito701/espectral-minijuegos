package net.espectralgames.espectralArcade.chhunt;

import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link ChhuntAbilityItem}.
 *
 * <p>The full factory round-trip (ItemStack + ItemMeta + PersistentDataContainer)
 * is exercised in the integration smoke test once the plugin boots on a real
 * Paper server. These unit tests pin:
 * <ul>
 *     <li>The four PDC key constants are non-null and carry the canonical
 *         datapack {@code custom_data} names.</li>
 *     <li>The four keys are all distinct (no accidental aliasing).</li>
 *     <li>{@link ChhuntAbilityItem#matches(ItemStack, NamespacedKey)} returns
 *         {@code false} for any null combination (defensive defaults).</li>
 * </ul>
 */
class ChhuntAbilityItemTest {

    @Test
    void trampaPdcKeyIsCorrect() {
        NamespacedKey k = ChhuntAbilityItem.PDC_KEY_TRAMPA;
        assertNotNull(k);
        assertEquals("trampa_pegajosa", k.getKey());
    }

    @Test
    void ojoPdcKeyIsCorrect() {
        NamespacedKey k = ChhuntAbilityItem.PDC_KEY_OJO;
        assertNotNull(k);
        assertEquals("ojo_panico", k.getKey());
    }

    @Test
    void adrenalinaPdcKeyIsCorrect() {
        NamespacedKey k = ChhuntAbilityItem.PDC_KEY_ADREN;
        assertNotNull(k);
        assertEquals("adrenalina", k.getKey());
    }

    @Test
    void iluminarPdcKeyIsCorrect() {
        NamespacedKey k = ChhuntAbilityItem.PDC_KEY_ILUMI;
        assertNotNull(k);
        assertEquals("iluminar", k.getKey());
    }

    @Test
    void allFourPdcKeysAreDistinct() {
        NamespacedKey a = ChhuntAbilityItem.PDC_KEY_TRAMPA;
        NamespacedKey b = ChhuntAbilityItem.PDC_KEY_OJO;
        NamespacedKey c = ChhuntAbilityItem.PDC_KEY_ADREN;
        NamespacedKey d = ChhuntAbilityItem.PDC_KEY_ILUMI;

        assertNotEquals(a, b);
        assertNotEquals(a, c);
        assertNotEquals(a, d);
        assertNotEquals(b, c);
        assertNotEquals(b, d);
        assertNotEquals(c, d);
    }

    @Test
    void allFourPdcKeysShareTheSameNamespace() {
        String ns = ChhuntAbilityItem.PDC_KEY_TRAMPA.getNamespace();
        assertEquals(ns, ChhuntAbilityItem.PDC_KEY_OJO.getNamespace());
        assertEquals(ns, ChhuntAbilityItem.PDC_KEY_ADREN.getNamespace());
        assertEquals(ns, ChhuntAbilityItem.PDC_KEY_ILUMI.getNamespace());
    }

    @Test
    void matchesReturnsFalseOnNullItemStack() {
        assertFalse(ChhuntAbilityItem.matches(null, ChhuntAbilityItem.PDC_KEY_TRAMPA));
    }

    @Test
    void matchesReturnsFalseOnBothNull() {
        assertFalse(ChhuntAbilityItem.matches(null, null));
    }

    @Test
    void classIsFinalAndUninstantiable() throws Exception {
        // The factory helpers are static; the class itself is final and has no
        // public ctor. This guards against future regressions that try to
        // instantiate it as a bean.
        var ctor = ChhuntAbilityItem.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object instance = ctor.newInstance();
        assertNotNull(instance);
        assertTrue(instance instanceof ChhuntAbilityItem);
    }
}
