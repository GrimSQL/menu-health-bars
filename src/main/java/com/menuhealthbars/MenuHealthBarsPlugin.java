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
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.NpcDespawned;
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

    @Provides
    MenuHealthBarsConfig provideConfig(ConfigManager manager)
    {
        return manager.getConfig(MenuHealthBarsConfig.class);
    }

    @Override
    protected void shutDown()
    {
        rows.clear();
    }

    @Subscribe(priority = -1)
    public void onMenuOpened(MenuOpened event)
    {
        rows.clear();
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
            row.refresh();
            rows.add(row);
            entry.setTarget(entry.getTarget() + "<img=" + index + ">");
        }
    }

    @Subscribe
    public void onGameTick(GameTick tick)
    {
        if (!client.isMenuOpen())
        {
            rows.clear();
            return;
        }
        for (Row row : rows)
        {
            row.refresh();
        }
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned event)
    {
        rows.removeIf(row ->
        {
            if (row.npc != event.getNpc())
            {
                return false;
            }
            icons.updateChatIcon(row.slot, BarImage.blank(row.both));
            return true;
        });
    }

    private final class Row
    {
        private final NPC npc;
        private final int slot;
        private final boolean bar = config.showBar();
        private final boolean hp = config.showHp();
        private final boolean percent = config.showPercent();
        private final boolean both = hp && percent;
        private int lastRatio = Integer.MIN_VALUE;
        private int lastScale;
        private int lastId;

        private Row(NPC npc, int slot)
        {
            this.npc = npc;
            this.slot = slot;
        }

        private void refresh()
        {
            int scale = npc.getHealthScale();
            int ratio = npc.isDead() ? 0 : npc.getHealthRatio();
            int id = npc.getId();
            if (lastRatio == ratio && lastScale == scale && lastId == id)
            {
                return;
            }
            lastRatio = ratio;
            lastScale = scale;
            lastId = id;
            // Reserve the same width when health is unknown. A later hit can reveal it.
            if (scale <= 0 || ratio < 0 || ratio > scale)
            {
                icons.updateChatIcon(slot, BarImage.blank(both));
                return;
            }
            Integer max = hp ? npcs.getHealth(id) : null;
            String label = BarImage.label(ratio, scale, max, percent);
            icons.updateChatIcon(slot, BarImage.draw(ratio, scale, bar, label, both));
        }
    }
}
