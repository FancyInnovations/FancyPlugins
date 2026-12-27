package com.fancyinnovations.fancyholograms.tests.mocks;

import com.fancyinnovations.fancyholograms.api.HologramConfiguration;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import com.fancyinnovations.fancyholograms.storage.HologramStorage;
import org.bukkit.event.Event;

/**
 * Keeps test holograms out of player refresh tasks and other plugins' load and unload listeners.
 */
public class TestRegistry extends HologramRegistryImpl {

    public TestRegistry(HologramStorage storage) {
        this(FancyHologramsPlugin.get().getHologramConfiguration(), storage);
    }

    public TestRegistry(HologramConfiguration config, HologramStorage storage) {
        super(config, storage);
    }

    @Override
    public Hologram create(HologramData data) {
        return new HologramMock(data);
    }

    @Override
    protected void refreshHologram(Hologram hologram) {
    }

    @Override
    protected void callEvent(Event event) {
    }
}
