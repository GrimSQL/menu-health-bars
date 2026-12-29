package com.menuhealthbars;

import com.google.inject.Guice;
import java.util.concurrent.atomic.AtomicReference;
import net.runelite.api.Client;
import net.runelite.api.IndexedSprite;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.events.MenuOpened;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.game.NPCManager;
import net.runelite.client.game.SpriteManager;
import org.junit.Test;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class MenuIntegrationTest
{
    @Test
    public void menuOpenedRegistersNativeSpriteAndPreservesExistingIcons()
    {
        Client client = mock(Client.class);
        when(client.isClientThread()).thenReturn(true);
        IndexedSprite existing = mock(IndexedSprite.class);
        AtomicReference<IndexedSprite[]> table = new AtomicReference<>(new IndexedSprite[]{existing});
        when(client.getModIcons()).thenAnswer(call -> table.get());
        doAnswer(call ->
        {
            table.set(call.getArgument(0));
            return null;
        }).when(client).setModIcons(any());
        when(client.createIndexedSprite()).thenAnswer(call -> mock(IndexedSprite.class));
        ConfigManager config = mock(ConfigManager.class);
        when(config.getConfig(MenuHealthBarsConfig.class)).thenReturn(new MenuHealthBarsConfig() {});
        EventBus bus = new EventBus(error -> { throw new AssertionError(error); });
        MenuHealthBarsPlugin plugin = new MenuHealthBarsPlugin();
        Guice.createInjector(plugin, binder ->
        {
            binder.bind(Client.class).toInstance(client);
            binder.bind(EventBus.class).toInstance(bus);
            binder.bind(ClientThread.class).toInstance(mock(ClientThread.class));
            binder.bind(SpriteManager.class).toInstance(mock(SpriteManager.class));
            binder.bind(NPCManager.class).toInstance(mock(NPCManager.class));
            binder.bind(ConfigManager.class).toInstance(config);
        }).injectMembers(plugin);

        bus.register(plugin);
        NPC npc = mock(NPC.class);
        when(npc.getHealthScale()).thenReturn(30);
        when(npc.getHealthRatio()).thenReturn(20);
        MenuEntry entry = mock(MenuEntry.class);
        when(entry.getNpc()).thenReturn(npc);
        when(entry.getOption()).thenReturn("Attack");
        when(entry.getTarget()).thenReturn("Greater Nechryael");
        when(entry.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        MenuOpened event = new MenuOpened();
        event.setMenuEntries(new MenuEntry[]{entry});
        bus.post(event);

        verify(entry).setTarget("Greater Nechryael<img=1>");
        assertEquals(2, table.get().length);
        assertSame(existing, table.get()[0]);
        verify(table.get()[1]).setOriginalWidth(60);
        verify(table.get()[1]).setOriginalHeight(12);
        bus.unregister(plugin);
        plugin.shutDown();
    }
}
