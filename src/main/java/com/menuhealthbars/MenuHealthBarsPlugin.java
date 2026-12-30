package com.menuhealthbars;

import com.google.inject.Provides;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ChatIconManager;
import net.runelite.client.game.NPCManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.util.Text;

@PluginDescriptor(
    name = "Menu Health Bars",
    description = "Show a separate health bar next to each NPC Attack option in the right-click menu",
    tags = {"hp", "menu", "hitpoints", "stack", "barrage", "slayer", "npc"}
)
public class MenuHealthBarsPlugin extends Plugin
{
    private static final Set<MenuAction> NPC_ACTIONS = EnumSet.of(
        MenuAction.NPC_FIRST_OPTION, MenuAction.NPC_SECOND_OPTION, MenuAction.NPC_THIRD_OPTION,
        MenuAction.NPC_FOURTH_OPTION, MenuAction.NPC_FIFTH_OPTION);

    @Inject private Client client;
    @Inject private ChatIconManager icons;
    @Inject private NPCManager npcs;
    @Inject private MenuHealthBarsConfig config;

    // RuneLite owns icon IDs for the session. Reuse slots across menus and plugin toggles.
    private final List<Integer> slots = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private final HealthHistory history = new HealthHistory();
    private long openedAt;
    private int pulse;
    private boolean pulsing;

    @Provides
    MenuHealthBarsConfig provideConfig(ConfigManager manager)
    {
        return manager.getConfig(MenuHealthBarsConfig.class);
    }

    @Override
    protected void shutDown()
    {
        reset();
    }

    private void reset()
    {
        history.clear();
        rows.clear();
        pulsing = false;
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() != GameState.LOGGED_IN && event.getGameState() != GameState.LOADING)
        {
            reset();
        }
    }

    @Subscribe
    public void onActorDeath(ActorDeath event)
    {
        if (event.getActor() instanceof NPC)
        {
            history.forget((NPC) event.getActor());
        }
    }

    @Subscribe
    public void onNpcSpawned(NpcSpawned event)
    {
        history.forget(event.getNpc());
    }

    @Subscribe
    public void onNpcChanged(NpcChanged event)
    {
        history.forget(event.getNpc());
    }

    @Subscribe(priority = -1)
    public void onMenuOpened(MenuOpened event)
    {
        rows.clear();
        pulsing = false;
        pulse = 10;
        openedAt = System.nanoTime();
        if (!config.showBar() && !config.showHp() && !config.showPercent())
        {
            return;
        }

        List<MenuEntry> attacks = new ArrayList<>();
        Map<WorldPoint, Set<NPC>> tiles = new HashMap<>();
        boolean stacksOnly = config.stacksOnly();
        for (MenuEntry entry : event.getMenuEntries())
        {
            if (!NPC_ACTIONS.contains(entry.getType()) || !"Attack".equalsIgnoreCase(Text.removeTags(entry.getOption())))
            {
                continue;
            }
            NPC npc = entry.getNpc();
            if (npc != null)
            {
                attacks.add(entry);
                if (stacksOnly)
                {
                    tiles.computeIfAbsent(npc.getWorldLocation(), k -> new HashSet<>()).add(npc);
                }
            }
        }

        for (MenuEntry entry : attacks)
        {
            NPC npc = entry.getNpc();
            if (stacksOnly && tiles.get(npc.getWorldLocation()).size() < 2)
            {
                continue;
            }
            if (rows.size() == slots.size())
            {
                slots.add(icons.reserveChatIcon());
            }
            Row row = new Row(npc, slots.get(rows.size()));
            int index = icons.chatIconIndex(row.slot);
            if (index < 0)
            {
                continue;
            }
            rows.add(row);
            entry.setTarget(entry.getTarget() + "<img=" + index + ">");
        }
        refreshRows();
    }

    @Subscribe
    public void onGameTick(GameTick tick)
    {
        if (config.rememberHp())
        {
            WorldView view = client.getTopLevelWorldView();
            if (view != null)
            {
                for (NPC npc : view.npcs())
                {
                    int ratio = npc.getHealthRatio();
                    if (ratio >= 0)
                    {
                        history.observe(npc, npc.getId(), ratio, npc.getHealthScale());
                    }
                }
            }
        }
        else
        {
            history.clear();
        }
        if (!client.isMenuOpen())
        {
            rows.clear();
            pulsing = false;
            return;
        }
        refreshRows();
    }

    private void refreshRows()
    {
        int highest = 0;
        int lowest = Integer.MAX_VALUE;
        for (Row row : rows)
        {
            row.readHealth();
            if (row.estimate > 0)
            {
                highest = Math.max(highest, row.estimate);
                lowest = Math.min(lowest, row.estimate);
            }
        }
        pulsing = highest > lowest;
        for (Row row : rows)
        {
            row.leader = pulsing && row.estimate == highest;
            row.paint(row.leader ? pulse : -1);
        }
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        if (pulsing)
        {
            animate(System.nanoTime() - openedAt);
        }
    }

    // A slow cosine wave with discrete shades limits native sprite conversions.
    static int shade(long elapsed)
    {
        return (int) Math.round(5 + 5 * Math.cos(elapsed * (2 * Math.PI / 1_400_000_000L)));
    }

    void animate(long elapsed)
    {
        if (!client.isMenuOpen())
        {
            rows.clear();
            pulsing = false;
            return;
        }
        int next = shade(elapsed);
        if (pulse != next)
        {
            pulse = next;
            for (Row row : rows)
            {
                if (row.leader)
                {
                    row.paint(pulse);
                }
            }
        }
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned event)
    {
        history.forget(event.getNpc());
        boolean removed = rows.removeIf(row ->
        {
            if (row.npc != event.getNpc())
            {
                return false;
            }
            icons.updateChatIcon(row.slot, BarImage.blank(row.both));
            return true;
        });
        if (removed && client.isMenuOpen())
        {
            refreshRows();
        }
    }

    private final class Row
    {
        private final NPC npc;
        private final int slot;
        private final boolean bar = config.showBar();
        private final boolean hp = config.showHp();
        private final boolean percent = config.showPercent();
        private final boolean both = hp && percent;
        private final boolean compare = config.pulseHighest();
        private final boolean assumeFull = config.assumeFull();
        private boolean leader;
        private int estimate;
        private Integer maximum;
        private int paintedShade = Integer.MIN_VALUE;
        private int lastRatio = Integer.MIN_VALUE;
        private int lastScale;
        private int lastId;

        private Row(NPC npc, int slot)
        {
            this.npc = npc;
            this.slot = slot;
        }

        private void readHealth()
        {
            int scale = npc.getHealthScale();
            int ratio = npc.getHealthRatio();
            int id = npc.getId();
            if (config.rememberHp())
            {
                HealthHistory.Reading reading = history.observe(npc, id, ratio, scale);
                if (reading != null)
                {
                    ratio = reading.ratio;
                    scale = reading.scale;
                }
            }
            if (npc.isDead() || ratio == 0)
            {
                ratio = 0;
                scale = 100;
            }
            else if (assumeFull && (scale <= 0 || ratio < 0 || ratio > scale))
            {
                ratio = 100;
                scale = 100;
            }
            if (lastRatio == ratio && lastScale == scale && lastId == id)
            {
                return;
            }
            lastRatio = ratio;
            lastScale = scale;
            lastId = id;
            paintedShade = Integer.MIN_VALUE;
            maximum = (hp || compare) ? npcs.getHealth(id) : null;
            estimate = compare && maximum != null && maximum > 0 && scale > 1 && ratio > 0 && ratio <= scale
                ? BarImage.estimate(ratio, scale, maximum) : 0;
        }

        private void paint(int shade)
        {
            if (paintedShade == shade)
            {
                return;
            }
            paintedShade = shade;
            // Reserve the same width when health is unknown. A later hit can reveal it.
            if (lastScale <= 0 || lastRatio < 0 || lastRatio > lastScale)
            {
                icons.updateChatIcon(slot, BarImage.blank(both));
                return;
            }
            String label = BarImage.label(lastRatio, lastScale, hp ? maximum : null, percent);
            icons.updateChatIcon(slot, BarImage.draw(lastRatio, lastScale, bar, label, both, shade));
        }
    }
}
