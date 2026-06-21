package net.espectralgames.espectralArcade.api;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ArcadePlayer}.
 * <p>
 * Covers: tag CRUD, stats map, gameId getter/setter (added by this test
 * suite if missing), {@link ArcadePlayer#reset()}, and the static
 * {@link ArcadePlayer#of(Player)} factory which delegates to a mocked Bukkit
 * player.
 */
class ArcadePlayerTest {

    private static final UUID TEST_UUID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final String TEST_NAME = "TestPlayer";

    @Test
    void hasTagReturnsFalseByDefault() {
        ArcadePlayer ap = new ArcadePlayer(TEST_UUID, TEST_NAME);
        assertFalse(ap.hasTag(PlayerTag.ANVILSTORM));
    }

    @Test
    void addTagThenHasTagReturnsTrue() {
        ArcadePlayer ap = new ArcadePlayer(TEST_UUID, TEST_NAME);
        ap.addTag(PlayerTag.ANVILSTORM);
        assertTrue(ap.hasTag(PlayerTag.ANVILSTORM));
    }

    @Test
    void removeTagThenHasTagReturnsFalse() {
        ArcadePlayer ap = new ArcadePlayer(TEST_UUID, TEST_NAME);
        ap.addTag(PlayerTag.ANVILSTORM);
        ap.removeTag(PlayerTag.ANVILSTORM);
        assertFalse(ap.hasTag(PlayerTag.ANVILSTORM));
    }

    @Test
    void statsMapStartsEmpty() {
        ArcadePlayer ap = new ArcadePlayer(TEST_UUID, TEST_NAME);
        assertTrue(ap.getStats().isEmpty());
    }

    @Test
    void statsMapStoresPutAndGet() {
        ArcadePlayer ap = new ArcadePlayer(TEST_UUID, TEST_NAME);
        ap.getStats().put("kills", 3);
        assertEquals(3, ap.getStats().get("kills"));
    }

    @Test
    void gameIdStartsAtZero() {
        ArcadePlayer ap = new ArcadePlayer(TEST_UUID, TEST_NAME);
        assertEquals(0, ap.getGameId());
    }

    @Test
    void setGameIdUpdatesValue() {
        ArcadePlayer ap = new ArcadePlayer(TEST_UUID, TEST_NAME);
        ap.setGameId(42);
        assertEquals(42, ap.getGameId());
    }

    @Test
    void resetClearsTagsAndGameId() {
        ArcadePlayer ap = new ArcadePlayer(TEST_UUID, TEST_NAME);
        ap.addTag(PlayerTag.ANVILSTORM);
        ap.addTag(PlayerTag.SPLEEF);
        ap.setGameId(99);
        ap.getStats().put("kills", 5);

        ap.reset();

        assertFalse(ap.hasTag(PlayerTag.ANVILSTORM));
        assertFalse(ap.hasTag(PlayerTag.SPLEEF));
        assertEquals(0, ap.getGameId());
        // Stats may or may not be cleared by reset() — the contract here is
        // only that identity (uuid/name) is preserved and tags are gone.
    }

    @Test
    void resetKeepsUuidAndName() {
        ArcadePlayer ap = new ArcadePlayer(TEST_UUID, TEST_NAME);
        ap.reset();
        assertEquals(TEST_UUID, ap.getUuid());
        assertEquals(TEST_NAME, ap.getName());
    }

    @Test
    void ofFactoryWrapsBukkitPlayer() {
        Player mockPlayer = mock(Player.class);
        when(mockPlayer.getUniqueId()).thenReturn(TEST_UUID);
        when(mockPlayer.getName()).thenReturn(TEST_NAME);

        ArcadePlayer ap = ArcadePlayer.of(mockPlayer);

        assertEquals(TEST_UUID, ap.getUuid());
        assertEquals(TEST_NAME, ap.getName());
    }

    @Test
    void constructorStoresUuidAndName() {
        ArcadePlayer ap = new ArcadePlayer(TEST_UUID, TEST_NAME);
        assertEquals(TEST_UUID, ap.getUuid());
        assertEquals(TEST_NAME, ap.getName());
    }
}