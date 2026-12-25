package com.fancyinnovations.fancyworlds.worlds.storage.json;

import com.fancyinnovations.fancyworlds.main.FancyWorldsPlugin;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import de.oliver.jdb.JDB;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public class JsonPreGenStorage {

    private final JDB jdb;

    public JsonPreGenStorage() {
        this.jdb = new JDB("plugins/FancyWorlds/data/pre_generator");
    }

    public void save(PreGenData data) {
        try {
            jdb.set(data.worldId().toString(), data);
        } catch (IOException e) {
            FancyWorldsPlugin.get().getFancyLogger().error("Failed to save pre-generation task for world " + data.worldName(), ThrowableProperty.of(e));
        }
    }

    public Collection<PreGenData> getAll() {
        List<PreGenData> tasks = new ArrayList<>();
        try {
            List<PreGenData> all = jdb.getAll("", PreGenData.class);
            for (PreGenData task : all) {
                if (task != null) {
                    tasks.add(task);
                }
            }
        } catch (IOException e) {
            FancyWorldsPlugin.get().getFancyLogger().error("Failed to load pre-generation tasks", ThrowableProperty.of(e));
        }
        return tasks;
    }

    public void delete(UUID worldId) {
        jdb.delete(worldId.toString());
    }
}
