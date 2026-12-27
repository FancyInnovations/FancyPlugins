package com.fancyinnovations.fancyholograms.util;

import org.bukkit.Bukkit;

public class PluginUtils {

    public static boolean isFancyNpcsEnabled() {
        return Bukkit.getPluginManager().isPluginEnabled("FancyNpcs");
    }

    public static boolean isFloodgateEnabled() {
        return Bukkit.getPluginManager().isPluginEnabled("floodgate");
    }

    public static boolean isViaVersionEnabled() {
        return Bukkit.getPluginManager().isPluginEnabled("ViaVersion");
    }
}
