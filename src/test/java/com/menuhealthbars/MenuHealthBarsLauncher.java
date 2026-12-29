package com.menuhealthbars;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public final class MenuHealthBarsLauncher
{
    public static void main(String[] args) throws Exception
    {
        ExternalPluginManager.loadBuiltin(MenuHealthBarsPlugin.class);
        RuneLite.main(args);
    }
}
