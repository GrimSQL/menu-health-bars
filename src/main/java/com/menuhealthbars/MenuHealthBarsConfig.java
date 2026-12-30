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
        description = "Pulse green on the highest estimated HP in the menu when at least two values differ")
    default boolean pulseHighest()
    {
        return false;
    }

    @ConfigItem(keyName = "fadeLower", name = "Fade lower HP", position = 5,
        description = "Keep the highest known HP bright and dim all other Attack rows, including unknown HP")
    default boolean fadeLower()
    {
        return false;
    }

    @ConfigItem(keyName = "hideCombatLevel", name = "Hide combat level", position = 6,
        description = "Remove the combat level from NPC Attack rows to make the menu narrower")
    default boolean hideCombatLevel()
    {
        return false;
    }

    @ConfigItem(keyName = "rememberHp", name = "Remember last HP", position = 7,
        description = "Keep the last HP after its bar fades.<br>"
            + "Healing can make it inaccurate.<br>"
            + "Respawns start fresh.")
    default boolean rememberHp()
    {
        return true;
    }

    @ConfigItem(keyName = "assumeFull", name = "Assume full HP", position = 8,
        description = "If HP is unknown, assume 100%.<br>"
            + "The NPC may already be injured.<br>"
            + "Pulse and fade use this estimate.")
    default boolean assumeFull()
    {
        return false;
    }
}
