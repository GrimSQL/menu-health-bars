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
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Point;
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
    private boolean pulseHighest;
    private boolean fadeLower;
    private boolean fading;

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
        clearRows();
    }

    private void clearRows()
    {
        rows.clear();
        pulsing = false;
        fading = false;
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
        clearRows();
        pulse = 10;
        openedAt = System.nanoTime();
        fadeLower = config.fadeLower();
        boolean hideLevel = config.hideCombatLevel();
        boolean showSprite = config.showBar() || config.showHp() || config.showPercent();
        pulseHighest = showSprite && config.pulseHighest();
        if (!showSprite && !fadeLower && !hideLevel)
        {
            return;
        }

        MenuEntry[] entries = event.getMenuEntries();
        Map<WorldPoint, Set<NPC>> tiles = new HashMap<>();
        boolean stacksOnly = (showSprite || fadeLower) && config.stacksOnly();
        if (stacksOnly)
        {
            for (MenuEntry entry : entries)
            {
                if (isAttack(entry))
                {
                    NPC npc = entry.getNpc();
                    tiles.computeIfAbsent(npc.getWorldLocation(), k -> new HashSet<>()).add(npc);
                }
            }
        }

        for (int i = 0; i < entries.length; i++)
        {
            MenuEntry entry = entries[i];
            if (!isAttack(entry))
            {
                continue;
            }
            String target = hideLevel ? MenuText.hideLevel(entry.getTarget()) : entry.getTarget();
            if ((!showSprite && !fadeLower) || (stacksOnly && tiles.get(entry.getNpc().getWorldLocation()).size() < 2))
            {
                if (!target.equals(entry.getTarget()))
                {
                    entry.setTarget(target);
                }
                continue;
            }
            rows.add(new Row(entry, entries.length - 1 - i, target, showSprite));
        }
        refreshRows();
    }

    private static boolean isAttack(MenuEntry entry)
    {
        return NPC_ACTIONS.contains(entry.getType()) && entry.getNpc() != null
            && "Attack".equalsIgnoreCase(Text.removeTags(entry.getOption()));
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
            clearRows();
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
        pulsing = pulseHighest && highest > lowest;
        fading = false;
        for (Row row : rows)
        {
            row.leader = pulsing && row.estimate == highest;
            boolean dim = fadeLower && row.estimate < highest;
            fading |= dim;
            row.style(dim);
            row.paint(dim ? BarImage.FADED : row.leader ? pulse : BarImage.NORMAL);
        }
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        if (fading && client.isMenuOpen())
        {
            int hovered = hoveredRow();
            for (Row row : rows)
            {
                row.dimAction(row.faded && row.position != hovered);
            }
        }
        if (pulsing)
        {
            animate(System.nanoTime() - openedAt);
        }
    }

    // Let the client apply its own hover colour to Attack under the pointer.
    private int hoveredRow()
    {
        Point mouse = client.getMouseCanvasPosition();
        Menu menu = client.getMenu();
        int x = mouse.getX() - menu.getMenuX();
        int y = mouse.getY() - menu.getMenuY();
        if (x < 0 || x >= menu.getMenuWidth() || y < 19 || y >= menu.getMenuHeight())
        {
            return -1;
        }
        return (y - 19) / 15 + client.getMenuScroll();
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
            clearRows();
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
            if (row.slot >= 0)
            {
                icons.updateChatIcon(row.slot, BarImage.blank(row.both));
            }
            return true;
        });
        if (removed && client.isMenuOpen())
        {
            refreshRows();
        }
    }

    private final class Row
    {
        private final MenuEntry entry;
        private final int position;
        private final String option;
        private final String target;
        private final String icon;
        private final NPC npc;
        private final int slot;
        private final boolean bar = config.showBar();
        private final boolean hp = config.showHp();
        private final boolean percent = config.showPercent();
        private final boolean both = hp && percent;
        private final boolean compare = pulseHighest || fadeLower;
        private final boolean assumeFull = config.assumeFull();
        private boolean leader;
        private String lastTarget;
        private String lastOption;
        private boolean faded;
        private boolean actionDimmed;
        private int estimate;
        private Integer maximum;
        private int paintedShade = Integer.MIN_VALUE;
        private int lastRatio = Integer.MIN_VALUE;
        private int lastScale;
        private int lastId;

        private Row(MenuEntry entry, int position, String target, boolean showSprite)
        {
            this.entry = entry;
            this.position = position;
            this.option = entry.getOption();
            this.lastOption = option;
            this.target = target;
            this.npc = entry.getNpc();
            if (showSprite && rows.size() == slots.size())
            {
                slots.add(icons.reserveChatIcon());
            }
            int candidate = showSprite ? slots.get(rows.size()) : -1;
            int index = showSprite ? icons.chatIconIndex(candidate) : -1;
            this.slot = index >= 0 ? candidate : -1;
            this.icon = index >= 0 ? "<img=" + index + ">" : "";
        }

        private void style(boolean dim)
        {
            if (lastTarget != null && faded == dim)
            {
                return;
            }
            faded = dim;
            dimAction(dim);
            // Leave later edits from other plugins alone, even if the leader changes.
            if (lastTarget == null || lastTarget.equals(entry.getTarget()))
            {
                String text = dim ? MenuText.fade(target, MenuText.FADED_TARGET) : target;
                lastTarget = text + icon;
                entry.setTarget(lastTarget);
            }
        }

        private void dimAction(boolean dim)
        {
            if (actionDimmed != dim && lastOption.equals(entry.getOption()))
            {
                actionDimmed = dim;
                lastOption = dim ? MenuText.fade(option, MenuText.FADED_ACTION) : option;
                entry.setOption(lastOption);
            }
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
            if (slot < 0)
            {
                return;
            }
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
