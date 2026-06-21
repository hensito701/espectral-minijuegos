package net.espectralgames.espectralArcade.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link MiniMessageBuilder}.
 * <p>
 * Focuses on the round-trip of MiniMessage strings into Adventure Components
 * that contain the expected plain text. The {@code prefix()} helper depends
 * on a {@code LangConfig} which needs heavy Bukkit wiring; those tests are
 * marked {@link Disabled} until LangConfig is mockable.
 */
class MiniMessageBuilderTest {

    @Test
    void minimessageProducesComponentWithExpectedText() {
        String plain = PlainTextComponentSerializer.plainText()
                .serialize(MiniMessageBuilder.minimessage("<red>Hi"));

        assertTrue(plain.contains("Hi"));
    }

    @Test
    void minimessagePreservesNestedColorTags() {
        // Outer green wraps an inner yellow — the inner "Yellow" must appear
        // and the outer word "Nested" must appear, but we don't assert on the
        // exact Adventure color tree here.
        String plain = PlainTextComponentSerializer.plainText()
                .serialize(MiniMessageBuilder
                        .minimessage("<green>Nested <yellow>Yellow</yellow> word</green>"));

        assertTrue(plain.contains("Nested"));
        assertTrue(plain.contains("Yellow"));
        assertTrue(plain.contains("word"));
    }

    @Test
    void minimessageReturnsNonNullComponent() {
        Component c = MiniMessageBuilder.minimessage("<white>x</white>");
        assertNotNull(c);
    }

    @Test
    @Disabled("requires LangConfig mock — see docs/PLAN_v1.0.0.md §6 for LangConfig wiring")
    void prefixDoesNotThrowWithNullLangConfig() {
        // Re-enable once LangConfig is mockable.
        assertDoesNotThrow(() -> {
            Component c = MiniMessageBuilder.prefix();
            assertNotNull(c);
            assertNotNull(PlainTextComponentSerializer.plainText().serialize(c));
        });
    }

    @Test
    @Disabled("requires LangConfig mock")
    void prefixIsNonEmpty() {
        // Re-enable once LangConfig is mockable.
        String plain = PlainTextComponentSerializer.plainText()
                .serialize(MiniMessageBuilder.prefix());
        assertFalse(plain.isEmpty());
    }
}