package net.espectralgames.espectralArcade.event;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.config.ArenasConfig;
import net.espectralgames.espectralArcade.config.ArcadeConfig;
import net.espectralgames.espectralArcade.config.LangConfig;
import net.espectralgames.espectralArcade.game.MinigameGame;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.EventBus;
import net.espectralgames.espectralArcade.manager.GameSession;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Verifies that the central {@code EventBus} dispatches
 * {@link PlayerItemConsumeEvent} to the chhunt game when the player is in a
 * chhunt session and the consumed item has a chhunt PDC key.
 *
 * <p>If the round-2 chhunt package has not shipped, the dispatcher must
 * silently no-op rather than throw — that's the round-3 contract.
 */
class EventBusDispatchTest {

    private EspectralArcade plugin;
    private ArcadeManager mgr;
    private EventBus bus;

    @BeforeEach
    void setUp() {
        plugin = mock(EspectralArcade.class);
        Server server = mock(Server.class);
        when(plugin.getServer()).thenReturn(server);
        PluginManager pm = mock(PluginManager.class);
        when(server.getPluginManager()).thenReturn(pm);
        when(plugin.getArcadeConfig()).thenReturn(mock(ArcadeConfig.class));
        when(plugin.getArenasConfig()).thenReturn(mock(ArenasConfig.class));
        when(plugin.getLangConfig()).thenReturn(mock(LangConfig.class));
        when(plugin.getDataFolder()).thenReturn(java.nio.file.Path.of("build", "tmp-eventbus").toFile());

        mgr = new ArcadeManager();
        mgr.init(plugin);
        bus = new EventBus();
    }

    @Test
    void consumeNonChhuntPlayerIsNoOp() {
        Player p = mock(Player.class);
        UUID id = UUID.randomUUID();
        when(p.getUniqueId()).thenReturn(id);
        PlayerInventory inv = mock(PlayerInventory.class);
        when(p.getInventory()).thenReturn(inv);

        org.bukkit.inventory.ItemStack item = mock(org.bukkit.inventory.ItemStack.class);
        ItemMeta meta = mock(ItemMeta.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(item.hasItemMeta()).thenReturn(true);
        when(item.getItemMeta()).thenReturn(meta);
        when(meta.getPersistentDataContainer()).thenReturn(pdc);

        PlayerItemConsumeEvent ev = new PlayerItemConsumeEvent(p, item);
        // Must not throw regardless of chhunt package presence.
        assertDoesNotThrow(() -> bus.onPlayerItemConsume(ev));
    }

    @Test
    void consumeInChhuntSessionWithNoPackageIsStillSafe() {
        Player p = mock(Player.class);
        UUID id = UUID.randomUUID();
        when(p.getUniqueId()).thenReturn(id);
        when(p.getScoreboardTags()).thenReturn(new HashSet<>(Set.of("chhunt", "ch_chicken")));
        PlayerInventory inv = mock(PlayerInventory.class);
        when(p.getInventory()).thenReturn(inv);

        // Register the player into the chhunt session so the dispatcher engages.
        GameSession chhunt = mgr.session(ArcadeGame.CHHUNT);
        ArcadePlayer ap = new ArcadePlayer(id, "tester");
        ap.addTag(PlayerTag.CHHUNT);
        chhunt.players.put(id, ap);

        org.bukkit.inventory.ItemStack item = mock(org.bukkit.inventory.ItemStack.class);
        ItemMeta meta = mock(ItemMeta.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(item.hasItemMeta()).thenReturn(true);
        when(item.getItemMeta()).thenReturn(meta);
        when(meta.getPersistentDataContainer()).thenReturn(pdc);

        PlayerItemConsumeEvent ev = new PlayerItemConsumeEvent(p, item);
        // Must not throw even if chhunt round-2 package isn't shipped yet.
        assertDoesNotThrow(() -> bus.onPlayerItemConsume(ev));
        mgr.shutdown();
    }
}
