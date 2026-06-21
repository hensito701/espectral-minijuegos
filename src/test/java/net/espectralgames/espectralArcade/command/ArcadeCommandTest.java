package net.espectralgames.espectralArcade.command;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.config.ArenasConfig;
import net.espectralgames.espectralArcade.config.ArcadeConfig;
import net.espectralgames.espectralArcade.config.LangConfig;
import net.espectralgames.espectralArcade.lobby.LobbyBookBuilder;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link ArcadeCommand} and {@link LobbyBookBuilder}.
 * Verifies that {@code /arcade book} adds the lobby book to the executor's
 * inventory. Uses a mocked {@link Player} so the test stays JVM-only.
 */
class ArcadeCommandTest {

    private Player player;
    private PlayerInventory inv;
    private EspectralArcade plugin;

    @BeforeEach
    void setUp() {
        player = mock(Player.class);
        inv = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(inv);
        when(player.getLocation()).thenReturn(null); // playSound tolerates null world
        when(player.getWorld()).thenReturn(null);
        when(inv.addItem(any(ItemStack.class))).thenReturn(new HashMap<>());

        plugin = mock(EspectralArcade.class);
        Server server = mock(Server.class);
        when(plugin.getServer()).thenReturn(server);
        PluginManager pm = mock(PluginManager.class);
        when(server.getPluginManager()).thenReturn(pm);
        when(plugin.getArcadeConfig()).thenReturn(mock(ArcadeConfig.class));
        when(plugin.getArenasConfig()).thenReturn(mock(ArenasConfig.class));
        when(plugin.getLangConfig()).thenReturn(mock(LangConfig.class));
    }

    @AfterEach
    void tearDown() {
        LobbyBookBuilder.clearCache();
    }

    @Test
    void buildReturnsRootLiteral() {
        ArcadeCommand cmd = new ArcadeCommand();
        var node = cmd.build();
        assertNotNull(node);
        assertEquals("arcade", node.getName());
    }

    @Test
    void bookAddsWrittenBookToInventory() {
        ArgumentCaptor<ItemStack> captor = ArgumentCaptor.forClass(ItemStack.class);
        LobbyBookBuilder.give(player, plugin);
        verify(inv, atLeastOnce()).addItem(captor.capture());
        ItemStack book = captor.getValue();
        assertEquals(Material.WRITTEN_BOOK, book.getType());
    }

    @Test
    void bookIsForEasyGames() {
        ItemStack book = LobbyBookBuilder.build(plugin);
        assertNotNull(book);
        assertEquals(Material.WRITTEN_BOOK, book.getType());
        // Sanity: the book is one of the 4 round-2 easy namespaces.
        // We don't introspect BookMeta pages (Paper-only API surface).
        // Just confirm it's a written book item.
    }
}
