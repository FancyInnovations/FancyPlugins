package com.fancyinnovations.fancyholograms.registry;

import com.fancyinnovations.fancyholograms.api.HologramRegistry;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.events.HologramsLoadEvent;
import com.fancyinnovations.fancyholograms.api.events.HologramsUnloadEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.storage.HologramStorage;
import com.google.common.collect.ImmutableList;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class HologramRegistryImpl implements HologramRegistry {

    private final Map<String, Hologram> holograms;

    public HologramRegistryImpl() {
        this.holograms = new ConcurrentHashMap<>();
    }

    @Override
    public boolean register(Hologram hologram) {
        FancyHologramsPlugin plugin = FancyHologramsPlugin.get();
        HologramStorage storage = plugin.getStorage();
        HologramData data = hologram.getData();

        synchronized (storage) {
            if (holograms.putIfAbsent(data.getName(), hologram) != null) {
                return false;
            }

            try {
                data.getTraitTrait().load();
                data.getTraitTrait().onRegister();
                plugin.getController().refreshHologram(hologram, Bukkit.getOnlinePlayers());
                return true;
            } catch (RuntimeException | LinkageError e) {
                holograms.remove(data.getName(), hologram);
                storage.invalidate(data);
                data.getTraitTrait().onUnregister();
                throw e;
            }
        }
    }

    @Override
    public boolean unregister(Hologram hologram) {
        HologramStorage storage = FancyHologramsPlugin.get().getStorage();
        HologramData data = hologram.getData();

        synchronized (storage) {
            if (holograms.get(data.getName()) != hologram) {
                return false;
            }

            if (!storage.delete(data)) {
                return false;
            }

            holograms.remove(data.getName());
            despawn(hologram);
            data.getTraitTrait().onUnregister();

            return true;
        }
    }

    private void despawn(Hologram hologram) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            hologram.despawnFrom(player);
        }
        hologram.getViewers().forEach(hologram::removeViewer);
    }

    public void unloadAll() {
        getAll().forEach(this::despawn);
        clear();
    }

    public void registerAll(Collection<HologramData> holograms) {
        FancyHologramsPlugin plugin = FancyHologramsPlugin.get();
        for (HologramData data : holograms) {
            Hologram hologram = plugin.getHologramFactory().apply(data);
            if (!register(hologram)) {
                throw new IllegalStateException("Could not register hologram " + data.getName());
            }
        }
    }

    public void restorePrevious(Collection<Hologram> previous) {
        for (Hologram hologram : previous) {
            register(hologram);
            hologram.getData().setHasChanges(true);
        }
    }

    public void notifyLoaded() {
        new HologramsLoadEvent(ImmutableList.copyOf(getAll())).callEvent();
    }

    public void notifyUnloaded(Collection<Hologram> previous) {
        new HologramsUnloadEvent(ImmutableList.copyOf(previous)).callEvent();
    }

    @Override
    public boolean contains(String name) {
        return holograms.containsKey(name);
    }

    @Override
    public Optional<Hologram> get(String name) {
        return Optional.ofNullable(holograms.get(name));
    }

    @Override
    public Hologram mustGet(String name) {
        if (!contains(name)) {
            throw new IllegalArgumentException("Hologram with name " + name + " does not exist!");
        }

        return holograms.get(name);
    }

    @Override
    public Collection<Hologram> getAll() {
        return Collections.unmodifiableCollection(holograms.values());
    }

    @Override
    public Collection<Hologram> getAllPersistent() {
        return getAll()
                .stream()
                .filter(hologram -> hologram.getData().isPersistent())
                .toList();
    }

    @Override
    public void clear() {
        HologramStorage storage = FancyHologramsPlugin.get().getStorage();
        synchronized (storage) {
            Collection<Hologram> unloaded = new ArrayList<>(holograms.values());
            for (Hologram hologram : unloaded) {
                storage.invalidate(hologram.getData());
            }

            holograms.clear();
            for (Hologram hologram : unloaded) {
                hologram.getData().getTraitTrait().onUnregister();
            }
        }
    }
}
