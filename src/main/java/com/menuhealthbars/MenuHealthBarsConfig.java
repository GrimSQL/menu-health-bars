package com.menuhealthbars;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup("menuhealthbars")
public interface MenuHealthBarsConfig extends Config
{
    @ConfigItem(keyName = "showBar", name = "Show health bar", position = 0,
        description = "Draw a green and red bar after the NPC's name and level")
    default boolean showBar()
    {
        return true;
    }

    @ConfigItem(keyName = "showPercent", name = "Show percentage", position = 1,
        description = "Show the percentage remaining on the game's health bar")
    default boolean showPercent()
    {
        return false;
    }

    @ConfigItem(keyName = "showHp", name = "Show estimated HP", position = 2,
        description = "Estimate remaining hitpoints when RuneLite knows the NPC's maximum HP")
    default boolean showHp()
    {
        return false;
    }

    @ConfigItem(keyName = "stacksOnly", name = "Stacks only", position = 3,
        description = "Require at least two attackable NPCs on the same tile in the menu")
    default boolean stacksOnly()
    {
        return false;
    }

    @ConfigItem(keyName = "pulseHighest", name = "Pulse highest HP", position = 4,
        description = "Pulse green on the highest estimated HP in the menu when at least two known values differ")
    default boolean pulseHighest()
    {
        return false;
    }
}
