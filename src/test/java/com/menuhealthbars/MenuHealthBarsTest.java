package com.menuhealthbars;

import java.awt.image.BufferedImage;
import java.util.Collections;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.IndexedObjectSet;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Point;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.client.game.ChatIconManager;
import net.runelite.client.game.NPCManager;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class MenuHealthBarsTest
{
    private static final String TARGET = "<col=ffff00>Greater Nechryael<col=ff0000> (level-200)";
    @Mock Client client;
    @Mock ChatIconManager icons;
    @Mock NPCManager npcs;
    @Mock MenuHealthBarsConfig config;
    @InjectMocks MenuHealthBarsPlugin plugin;

    @Before
    public void setup()
    {
        MockitoAnnotations.openMocks(this);
        when(config.showBar()).thenReturn(true);
        when(client.isMenuOpen()).thenReturn(true);
        when(icons.reserveChatIcon()).thenReturn(0, 1, 2, 3);
        when(icons.chatIconIndex(anyInt())).thenAnswer(i -> 100 + (int) i.getArgument(0));
    }

    private MenuEntry attack(int ratio, int x)
    {
        NPC npc = mock(NPC.class);
        when(npc.getHealthScale()).thenReturn(30);
        when(npc.getHealthRatio()).thenReturn(ratio);
        when(npc.getWorldLocation()).thenReturn(new WorldPoint(x, 101, 0));
        MenuEntry entry = mock(MenuEntry.class);
        when(entry.getNpc()).thenReturn(npc);
        when(entry.getType()).thenReturn(MenuAction.NPC_SECOND_OPTION);
        when(entry.getOption()).thenReturn("<col=ffffff>Attack</col>");
        when(entry.getTarget()).thenReturn(TARGET);
        doAnswer(call ->
        {
            doReturn(call.<String>getArgument(0)).when(entry).getOption();
            return entry;
        }).when(entry).setOption(anyString());
        doAnswer(call ->
        {
            doReturn(call.<String>getArgument(0)).when(entry).getTarget();
            return entry;
        }).when(entry).setTarget(anyString());
        return entry;
    }

    private void open(MenuEntry... entries)
    {
        MenuOpened event = new MenuOpened();
        event.setMenuEntries(entries);
        plugin.onMenuOpened(event);
        assertArrayEquals(entries, event.getMenuEntries());
    }

    @Test
    public void hideLevelKeepsNameTagsAndIconsAndSkipsOtherActions()
    {
        when(config.hideCombatLevel()).thenReturn(true);
        MenuEntry plain = attack(10, 8), tagged = attack(20, 8), unchanged = attack(15, 8);
        when(tagged.getTarget()).thenReturn("<img=5><col=123abc>Imp</col> <col=ff00>(level-2)</col><img=9>");
        when(unchanged.getTarget()).thenReturn("Guard (level-2) (East)");
        MenuEntry player = attack(10, 8), talk = attack(10, 8);
        when(player.getType()).thenReturn(MenuAction.PLAYER_SECOND_OPTION);
        when(talk.getOption()).thenReturn("Talk-to");
        open(plain, tagged, unchanged, player, talk);
        verify(plain).setTarget("<col=ffff00>Greater Nechryael<img=100>");
        verify(tagged).setTarget("<img=5><col=123abc>Imp</col><img=9><img=101>");
        verify(unchanged).setTarget("Guard (level-2) (East)<img=102>");
        verify(player, never()).setTarget(anyString());
        verify(talk, never()).setTarget(anyString());
    }

    @Test
    public void hideLevelWorksOnAllAttackRowsEvenWithoutSprites()
    {
        when(config.showBar()).thenReturn(false);
        when(config.hideCombatLevel()).thenReturn(true);
        when(config.stacksOnly()).thenReturn(true);
        MenuEntry solo = attack(10, 1), a = attack(10, 8), b = attack(20, 8);
        when(b.getTarget()).thenReturn("Imp (level-2)");
        open(solo, a, b);
        verify(solo).setTarget("<col=ffff00>Greater Nechryael");
        verify(a).setTarget("<col=ffff00>Greater Nechryael");
        verify(b).setTarget("Imp");
        verifyNoInteractions(icons);
    }

    @Test
    public void independentSpritesForIdenticalNames()
    {
        MenuEntry a = attack(6, 8), b = attack(25, 8);
        open(a, b);
        verify(a).setTarget(TARGET + "<img=100>");
        verify(b).setTarget(TARGET + "<img=101>");
        ArgumentCaptor<BufferedImage> img = ArgumentCaptor.forClass(BufferedImage.class);
        verify(icons).updateChatIcon(eq(0), img.capture());
        verify(icons).updateChatIcon(eq(1), img.capture());
        assertNotEquals(img.getAllValues().get(0).getRGB(28, 4), img.getValue().getRGB(28, 4));
        verifyNoInteractions(npcs);
    }

    @Test
    public void ignoresNonAttackRowsAndMissingActors()
    {
        MenuEntry examine = attack(7, 8), talk = attack(9, 8), player = attack(12, 8);
        when(examine.getType()).thenReturn(MenuAction.EXAMINE_NPC);
        when(talk.getOption()).thenReturn("Talk-to");
        when(player.getType()).thenReturn(MenuAction.PLAYER_SECOND_OPTION);
        MenuEntry missing = attack(7, 8);
        when(missing.getNpc()).thenReturn(null);
        open(examine, talk, player, missing);
        verifyNoInteractions(icons);
    }

    @Test
    public void withoutFallbacksUnknownHealthIsTransparentAndCanRecoverInPlace()
    {
        MenuEntry entry = attack(-1, 8);
        open(entry);
        NPC npc = entry.getNpc();
        when(npc.getHealthRatio()).thenReturn(15, -1, -1, 15);
        for (int i = 0; i < 4; i++)
        {
            plugin.onGameTick(new GameTick());
        }
        ArgumentCaptor<BufferedImage> img = ArgumentCaptor.forClass(BufferedImage.class);
        verify(icons, times(4)).updateChatIcon(eq(0), img.capture());
        for (int i = 0; i < 4; i++)
        {
            assertEquals(i % 2 == 0, img.getAllValues().get(i).getRGB(28, 4) == 0);
        }
    }

    @Test
    public void hpOnlyClearsWhenTransformedNpcHasNoMax()
    {
        when(config.showBar()).thenReturn(false);
        when(config.showHp()).thenReturn(true);
        MenuEntry entry = attack(15, 8);
        when(entry.getNpc().getId()).thenReturn(10, 11);
        when(npcs.getHealth(10)).thenReturn(205);
        when(npcs.getHealth(11)).thenReturn(null);
        open(entry);
        plugin.onGameTick(new GameTick());
        ArgumentCaptor<BufferedImage> img = ArgumentCaptor.forClass(BufferedImage.class);
        verify(icons, times(2)).updateChatIcon(eq(0), img.capture());
        BufferedImage last = img.getValue();
        for (int x = 0; x < last.getWidth(); x++)
        {
            for (int y = 0; y < last.getHeight(); y++)
            {
                assertEquals(0, last.getRGB(x, y));
            }
        }
    }

    @Test
    public void stacksUseDistinctActorsOnTheSameTile()
    {
        when(config.stacksOnly()).thenReturn(true);
        MenuEntry a = attack(5, 1), b = attack(27, 2), c = attack(3, 1);
        open(a, b, b, c);
        verify(b, never()).setTarget(anyString());
        verify(a).setTarget(anyString());
        verify(c).setTarget(anyString());
    }

    @Test
    public void refreshesWhileOpenThenReusesSlot()
    {
        MenuEntry a = attack(18, 8);
        open(a);
        when(a.getNpc().getHealthRatio()).thenReturn(5);
        plugin.onGameTick(new GameTick());
        verify(icons, times(2)).updateChatIcon(eq(0), any());
        when(client.isMenuOpen()).thenReturn(false);
        plugin.onGameTick(new GameTick());
        when(client.isMenuOpen()).thenReturn(true);
        when(a.getNpc().getHealthRatio()).thenReturn(1);
        plugin.onGameTick(new GameTick());
        verify(icons, times(2)).updateChatIcon(eq(0), any());
        open(attack(20, 1));
        verify(icons).reserveChatIcon();
    }

    @Test
    public void despawnClearsTheOldSprite()
    {
        MenuEntry a = attack(18, 8);
        open(a);
        plugin.onNpcDespawned(new NpcDespawned(a.getNpc()));
        ArgumentCaptor<BufferedImage> img = ArgumentCaptor.forClass(BufferedImage.class);
        verify(icons, times(2)).updateChatIcon(eq(0), img.capture());
        assertEquals(0, img.getValue().getRGB(28, 4));
    }

    @Test
    public void allOffLeavesMenuAlone()
    {
        when(config.showBar()).thenReturn(false);
        open(attack(4, 8));
        verifyNoInteractions(icons);
    }

    @Test
    public void defaultsToBarOnly()
    {
        MenuHealthBarsConfig defaults = new MenuHealthBarsConfig() {};
        assertTrue(defaults.showBar());
        assertFalse(defaults.showHp());
        assertFalse(defaults.showPercent());
        assertFalse(defaults.stacksOnly());
        assertFalse(defaults.pulseHighest());
        assertFalse(defaults.fadeLower());
        assertFalse(defaults.hideCombatLevel());
        assertTrue(defaults.rememberHp());
        assertFalse(defaults.assumeFull());
    }

    @Test
    public void lastReadingWinsOverAssumptionEvenAfterReopening()
    {
        when(config.rememberHp()).thenReturn(true);
        when(config.assumeFull()).thenReturn(true);
        MenuEntry entry = attack(8, 1);
        open(entry);
        int red = latest(0).getRGB(40, 4);
        when(entry.getNpc().getHealthRatio()).thenReturn(-1);
        when(entry.getNpc().getHealthScale()).thenReturn(-1);
        open(entry);
        assertNotEquals(0, red);
        assertEquals(red, latest(0).getRGB(40, 4));
        assertNotEquals(red, latest(0).getRGB(8, 4));
    }

    @Test
    public void assumedHpParticipatesInPulseUntilLiveReadingArrives()
    {
        when(config.assumeFull()).thenReturn(true);
        when(config.pulseHighest()).thenReturn(true);
        MenuEntry unknown = monster(-1, 1, 250);
        when(unknown.getNpc().getHealthScale()).thenReturn(-1);
        open(unknown, monster(15, 1, 250));
        checkPulse(0, true);
        assertEquals(latest(0).getRGB(8, 4), latest(0).getRGB(57, 4));
        when(unknown.getNpc().getHealthScale()).thenReturn(30);
        when(unknown.getNpc().getHealthRatio()).thenReturn(3);
        plugin.onGameTick(new GameTick());
        checkPulse(0, false);
        checkPulse(1, true);
        assertNotEquals(latest(0).getRGB(8, 4), latest(0).getRGB(57, 4));
    }

    @Test
    public void assumedFullUsesMaximumAndPercentageWithoutTheBar()
    {
        when(config.assumeFull()).thenReturn(true);
        when(config.showHp()).thenReturn(true);
        when(config.showPercent()).thenReturn(true);
        when(config.showBar()).thenReturn(false);
        open(monster(-1, 1, 250), monster(30, 1, 250));
        BufferedImage real = latest(1), assumed = latest(0);
        assertArrayEquals(real.getRGB(0, 0, 82, 12, null, 0, 82), assumed.getRGB(0, 0, 82, 12, null, 0, 82));
    }

    @Test
    public void deadNpcDoesNotBecomeFullAndRespawnStartsFresh()
    {
        when(config.rememberHp()).thenReturn(true);
        when(config.assumeFull()).thenReturn(true);
        MenuEntry entry = attack(8, 1);
        NPC npc = entry.getNpc();
        open(entry);
        when(npc.isDead()).thenReturn(true);
        when(npc.getHealthRatio()).thenReturn(-1);
        when(npc.getHealthScale()).thenReturn(-1);
        plugin.onGameTick(new GameTick());
        assertEquals(0xffb22a20, latest(0).getRGB(8, 4));
        plugin.onNpcDespawned(new NpcDespawned(npc));
        when(npc.isDead()).thenReturn(false);
        plugin.onNpcSpawned(new NpcSpawned(npc));
        open(entry);
        assertEquals(0xff15bb26, latest(0).getRGB(57, 4));
    }

    @Test
    public void deathClearsHistoryEvenWithoutAMenuOrDespawn()
    {
        when(config.rememberHp()).thenReturn(true);
        MenuEntry entry = attack(12, 1);
        open(entry);
        when(client.isMenuOpen()).thenReturn(false);
        plugin.onGameTick(new GameTick());
        plugin.onActorDeath(new ActorDeath(entry.getNpc()));
        when(entry.getNpc().getHealthRatio()).thenReturn(-1);
        when(client.isMenuOpen()).thenReturn(true);
        open(entry);
        assertEquals(0, latest(0).getRGB(8, 4));
    }

    @Test
    public void assumedHpIsNeverStoredAsAnObservation()
    {
        when(config.rememberHp()).thenReturn(true);
        when(config.assumeFull()).thenReturn(true);
        MenuEntry entry = attack(-1, 1);
        open(entry);
        assertEquals(0xff15bb26, latest(0).getRGB(57, 4));
        when(config.assumeFull()).thenReturn(false);
        open(entry);
        assertEquals(0, latest(0).getRGB(8, 4));
    }

    @Test
    public void sameIndexCannotTransferHealthAndHopClearsMemory()
    {
        when(config.rememberHp()).thenReturn(true);
        MenuEntry a = attack(15, 1), b = attack(-1, 1);
        assertEquals(a.getNpc().getIndex(), b.getNpc().getIndex());
        open(a);
        when(a.getNpc().getHealthRatio()).thenReturn(-1);
        open(a, b);
        assertNotEquals(0, latest(0).getRGB(8, 4));
        assertEquals(0, latest(1).getRGB(8, 4));
        GameStateChanged hop = new GameStateChanged();
        hop.setGameState(GameState.HOPPING);
        plugin.onGameStateChanged(hop);
        open(a);
        assertEquals(0, latest(0).getRGB(8, 4));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void readsDamageWhileMenuClosed()
    {
        when(config.rememberHp()).thenReturn(true);
        when(client.isMenuOpen()).thenReturn(false);
        MenuEntry a = attack(6, 8);
        WorldView view = mock(WorldView.class);
        IndexedObjectSet<NPC> actors = mock(IndexedObjectSet.class);
        when(client.getTopLevelWorldView()).thenReturn(view);
        doReturn(actors).when(view).npcs();
        NPC npc = a.getNpc();
        when(actors.iterator()).thenAnswer(call -> Collections.singleton(npc).iterator());
        plugin.onGameTick(new GameTick());
        verifyNoInteractions(icons);
        when(a.getNpc().getHealthRatio()).thenReturn(-1);
        open(a);
        assertEquals(0xffb22a20, latest(0).getRGB(40, 4));
    }

    private MenuEntry monster(int ratio, int id, Integer maximum)
    {
        MenuEntry entry = attack(ratio, 8);
        when(entry.getNpc().getId()).thenReturn(id);
        when(npcs.getHealth(id)).thenReturn(maximum);
        return entry;
    }

    private BufferedImage latest(int slot)
    {
        ArgumentCaptor<BufferedImage> img = ArgumentCaptor.forClass(BufferedImage.class);
        verify(icons, atLeastOnce()).updateChatIcon(eq(slot), img.capture());
        return img.getValue();
    }

    private void checkPulse(int slot, boolean highlighted)
    {
        int rgb = latest(slot).getRGB(6, 4);
        assertEquals(highlighted, ((rgb >> 8) & 255) > 100);
    }

    @Test
    public void fadeRestoresOriginalTagsWhenLeaderChangesWithoutSprites()
    {
        when(config.showBar()).thenReturn(false);
        when(config.fadeLower()).thenReturn(true);
        when(config.hideCombatLevel()).thenReturn(true);
        MenuEntry low = monster(8, 1, 205), high = monster(24, 1, 205);
        when(low.getTarget()).thenReturn("<img=5><col=123abc>Imp</col> (level-2)");
        open(low, high);
        verify(low).setOption(matches("<col=[a-f0-9]{6}>Attack</col>"));
        verify(low).setTarget(matches("<col=[a-f0-9]{6}><img=5>Imp</col>"));
        verify(high, never()).setOption(anyString());
        when(high.getNpc().getHealthRatio()).thenReturn(2);
        plugin.onGameTick(new GameTick());
        verify(low).setOption("<col=ffffff>Attack</col>");
        verify(low).setTarget("<img=5><col=123abc>Imp</col>");
        verify(high).setOption(matches("<col=[a-f0-9]{6}>Attack</col>"));
        verifyNoInteractions(icons);
    }

    @Test
    public void fadingPreservesHoverInScrolledMenu()
    {
        when(config.fadeLower()).thenReturn(true);
        MenuEntry low = monster(8, 1, 205), high = monster(24, 1, 205);
        when(low.getOption()).thenReturn("Attack");
        Menu menu = mock(Menu.class);
        when(client.getMenu()).thenReturn(menu);
        when(menu.getMenuWidth()).thenReturn(220);
        when(menu.getMenuHeight()).thenReturn(37);
        when(client.getMenuScroll()).thenReturn(1);
        when(client.getMouseCanvasPosition()).thenReturn(new Point(42, 30), new Point(42, 5));
        open(low, high);
        verify(low).setTarget(matches("<col=[a-f0-9]{6}>Greater Nechryael \\(level-200\\)</col><img=100>"));
        plugin.onClientTick(new ClientTick());
        verify(low).setOption("Attack");
        plugin.onClientTick(new ClientTick());
        verify(low, times(2)).setOption(matches("<col=[a-f0-9]{6}>Attack</col>"));
    }

    @Test
    public void fadeFollowsRemainingHpWithoutPulsing()
    {
        when(config.fadeLower()).thenReturn(true);
        MenuEntry large = monster(23, 1, 205), small = monster(30, 2, 60);
        open(large, small);
        checkPulse(0, false);
        assertEquals(0xff15bb26, latest(0).getRGB(8, 4));
        int faded = latest(1).getRGB(8, 4);
        assertEquals(255, faded >>> 24);
        assertTrue(((faded >> 8) & 255) < 0xbb);
        when(large.getNpc().getHealthRatio()).thenReturn(2);
        plugin.onGameTick(new GameTick());
        assertEquals(faded, latest(0).getRGB(8, 4));
        assertEquals(0xff15bb26, latest(1).getRGB(8, 4));
        plugin.onNpcDespawned(new NpcDespawned(small.getNpc()));
        assertEquals(0xff15bb26, latest(0).getRGB(8, 4));
    }

    @Test
    public void fadeAndPulseShareTiedLeaders()
    {
        when(config.fadeLower()).thenReturn(true);
        when(config.pulseHighest()).thenReturn(true);
        open(monster(23, 1, 205), monster(23, 1, 205), monster(7, 1, 205), monster(30, 2, null));
        checkPulse(0, true);
        checkPulse(1, true);
        assertNotEquals(0xff15bb26, latest(2).getRGB(8, 4));
        assertNotEquals(0xffb22a20, latest(2).getRGB(55, 4));
        assertEquals(latest(2).getRGB(8, 4), latest(3).getRGB(8, 4));
        open(monster(23, 1, 205), monster(23, 1, 205));
        assertEquals(0xff15bb26, latest(0).getRGB(8, 4));
        assertEquals(0xff15bb26, latest(1).getRGB(8, 4));
    }

    @Test
    public void fadeLeavesNoLeaderWhenAllUnknownAndRestoresAfterLosingLastReading()
    {
        when(config.fadeLower()).thenReturn(true);
        MenuEntry known = monster(8, 1, 205), unknown = monster(-1, 1, 205);
        open(known, unknown);
        verify(unknown).setOption(matches("<col=[a-f0-9]{6}>Attack</col>"));
        when(known.getNpc().getHealthRatio()).thenReturn(-1);
        plugin.onGameTick(new GameTick());
        verify(unknown).setOption("<col=ffffff>Attack</col>");
        verify(known, never()).setOption(anyString());
    }

    @Test
    public void rankChangesPreserveLabelsEditedByAnotherPlugin()
    {
        when(config.fadeLower()).thenReturn(true);
        MenuEntry low = monster(10, 1, 205), high = monster(24, 1, 205);
        open(low, high);
        low.setOption("<col=00ffff>Attack</col>");
        low.setTarget("<col=00ffff>Marked<img=100>");
        when(high.getNpc().getHealthRatio()).thenReturn(1);
        plugin.onGameTick(new GameTick());
        assertEquals("<col=00ffff>Attack</col>", low.getOption());
        assertEquals("<col=00ffff>Marked<img=100>", low.getTarget());
        assertEquals(0xff15bb26, latest(0).getRGB(8, 4));
    }

    @Test
    public void damageWithoutRankChangesDoesNotOverwriteMenuEdits()
    {
        when(config.fadeLower()).thenReturn(true);
        MenuEntry low = monster(10, 1, 205), high = monster(24, 1, 205);
        open(low, high);
        when(low.getNpc().getHealthRatio()).thenReturn(8);
        plugin.onGameTick(new GameTick());
        verify(low, times(1)).setTarget(anyString());
        verify(low, times(1)).setOption(anyString());
        verify(icons, times(2)).updateChatIcon(eq(0), any());
    }

    @Test
    public void fadeDimsNumbersInTextOnlyMode()
    {
        when(config.showBar()).thenReturn(false);
        when(config.showPercent()).thenReturn(true);
        when(config.fadeLower()).thenReturn(true);
        open(monster(15, 1, 205), monster(15, 2, 60));
        BufferedImage leader = latest(0), lower = latest(1);
        int digits = 0;
        for (int y = 0; y < leader.getHeight(); y++)
        {
            for (int x = 0; x < leader.getWidth(); x++)
            {
                if (leader.getRGB(x, y) == 0xffffffff)
                {
                    digits++;
                    assertNotEquals(0xffffffff, lower.getRGB(x, y));
                    assertEquals(255, lower.getRGB(x, y) >>> 24);
                }
            }
        }
        assertTrue(digits > 0);
    }

    @Test
    public void highestUsesHitpointsAndFollowsDamage()
    {
        when(config.pulseHighest()).thenReturn(true);
        MenuEntry large = monster(23, 1, 205), small = monster(30, 2, 60);
        open(large, small);
        checkPulse(0, true);
        checkPulse(1, false);
        when(large.getNpc().getHealthRatio()).thenReturn(2);
        plugin.onGameTick(new GameTick());
        checkPulse(0, false);
        checkPulse(1, true);
        plugin.onNpcDespawned(new NpcDespawned(large.getNpc()));
        checkPulse(1, false);
    }

    @Test
    public void ignoresUnknownAndDeadAndDoesNotPulseASingleReading()
    {
        when(config.pulseHighest()).thenReturn(true);
        open(monster(16, 1, 205), monster(30, 2, null), monster(-1, 3, 500), monster(0, 4, 200));
        checkPulse(0, false);
        checkPulse(1, false);
        checkPulse(2, false);
        checkPulse(3, false);
    }

    @Test
    public void tiedLeadersPulseTogetherButEqualGroupStaysQuiet()
    {
        when(config.pulseHighest()).thenReturn(true);
        open(monster(23, 1, 205), monster(23, 1, 205), monster(7, 1, 205));
        checkPulse(0, true);
        checkPulse(1, true);
        checkPulse(2, false);
        open(monster(30, 1, 205), monster(30, 1, 205));
        checkPulse(0, false);
        checkPulse(1, false);
    }

    @Test
    public void pulseOnlyRepaintsTheLeaderAndStopsAtMenuClose()
    {
        when(config.pulseHighest()).thenReturn(true);
        open(monster(23, 1, 205), monster(7, 1, 205));
        int first = latest(0).getRGB(6, 4);
        plugin.animate(700_000_000L);
        assertNotEquals(first, latest(0).getRGB(6, 4));
        verify(icons, times(1)).updateChatIcon(eq(1), any());
        clearInvocations(icons);
        when(client.isMenuOpen()).thenReturn(false);
        plugin.animate(1_400_000_000L);
        verifyNoInteractions(icons);
    }

    @Test
    public void textOnlyModePulsesNumbersWithoutDrawingABar()
    {
        when(config.showBar()).thenReturn(false);
        when(config.showPercent()).thenReturn(true);
        when(config.pulseHighest()).thenReturn(true);
        open(monster(15, 1, 205), monster(30, 2, 60));
        BufferedImage leader = latest(0);
        assertEquals(0, leader.getRGB(46, 4));
        int green = 0;
        for (int y = 0; y < leader.getHeight(); y++)
        {
            for (int x = 0; x < leader.getWidth(); x++)
            {
                int rgb = leader.getRGB(x, y);
                if (((rgb >> 8) & 255) > ((rgb >> 16) & 255) + 60)
                {
                    green++;
                }
            }
        }
        assertTrue(green > 0);
    }

    @Test
    public void valuesAreIndependent()
    {
        assertEquals("", BarImage.label(23, 30, null, false));
        assertEquals("77%", BarImage.label(23, 30, null, true));
        assertEquals("159", BarImage.label(23, 30, 205, false));
        assertEquals("159  77%", BarImage.label(23, 30, 205, true));
        assertEquals("0  0%", BarImage.label(0, 30, 205, true));
        assertEquals("205  100%", BarImage.label(30, 30, 205, true));
    }
}
