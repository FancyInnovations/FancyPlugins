package com.fancyinnovations.fancyworlds.listeners;

import com.fancyinnovations.fancyworlds.worlds.service.WorldOperations;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;

public class WorldLoadListener implements Listener {

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        WorldOperations.linkLoadedWorld(event.getWorld());
    }

}
