package com.fancyinnovations.fancyholograms.storage.json;

import com.fancyinnovations.fancyholograms.api.FancyHolograms;
import com.fancyinnovations.fancyholograms.api.data.BlockHologramData;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.storage.HologramStorage;
import com.fancyinnovations.fancyholograms.storage.json.model.JsonDataUnion;
import com.fancyinnovations.fancyholograms.storage.json.model.JsonHologramData;
import com.fancyinnovations.fancyholograms.storage.json.model.JsonTextHologramData;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import de.oliver.jdb.JDB;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

public class JsonStorage implements HologramStorage {

    public static final File DATA_DIR = new File("plugins/FancyHolograms/data/holograms");

    private final File dataDirectory;
    private final JDB jdb;
    private final Set<HologramData> invalidatedHolograms = Collections.newSetFromMap(new WeakHashMap<>());

    public JsonStorage() {
        this(DATA_DIR);
    }

    public JsonStorage(File dataDirectory) {
        this.dataDirectory = dataDirectory;
        this.jdb = new JDB(dataDirectory.getPath());
    }

    @Override
    public void saveBatch(Collection<HologramData> holograms) {
        try {
            saveBatchStrict(holograms);
        } catch (IOException e) {
            FancyHolograms.get().getFancyLogger().error(e.getMessage(), ThrowableProperty.of(e));
        }
    }

    public synchronized void saveBatchStrict(Collection<HologramData> holograms) throws IOException {
        IOException failure = null;

        for (HologramData hologram : holograms) {
            try {
                saveStrict(hologram);
            } catch (IOException | RuntimeException e) {
                IOException error = new IOException("Could not save " + hologram.getName() + " to " + hologram.getFilePath() + ".json", e);
                if (failure == null) {
                    failure = error;
                } else {
                    failure.addSuppressed(error);
                }
            }
        }

        if (failure != null) {
            throw failure;
        }
    }

    @Override
    public void save(HologramData hologram) {
        saveBatch(List.of(hologram));
    }

    private void saveStrict(HologramData hologram) throws IOException {
        if (!hologram.isPersistent()) {
            return;
        }

        if (invalidatedHolograms.contains(hologram)) {
            Optional<Hologram> registered = FancyHolograms.get().getRegistry().get(hologram.getName());
            if (registered.isEmpty() || registered.get().getData() != hologram) {
                return;
            }
            invalidatedHolograms.remove(hologram);
        }

        String path = hologram.getFilePath();
        if (path == null || path.isBlank()) {
            throw new IOException("Hologram has no file path");
        }

        JsonDataUnion union = switch (hologram.getType()) {
            case TEXT -> JsonAdapter.toUnion((TextHologramData) hologram);
            case ITEM -> JsonAdapter.toUnion((ItemHologramData) hologram);
            case BLOCK -> JsonAdapter.toUnion((BlockHologramData) hologram);
        };

        Map<String, JsonDataUnion> entries = readEntries(path);
        JsonDataUnion previous = entries.put(hologram.getName(), union);
        if (!union.equals(previous)) {
            jdb.set(path, entries.values());
        }

        hologram.getTraitTrait().save();
    }

    @Override
    public synchronized boolean delete(HologramData hologram) {
        String path = hologram.getFilePath();
        if (hologram.isPersistent() && path != null && !path.isBlank()) {
            try {
                deleteEntry(path, hologram.getName());
            } catch (IOException | RuntimeException e) {
                FancyHolograms.get().getFancyLogger().error(
                        "Could not delete " + hologram.getName() + " from " + path + ".json",
                        ThrowableProperty.of(e)
                );
                return false;
            }
        }

        invalidate(hologram);
        return true;
    }

    private void deleteEntry(String path, String name) throws IOException {
        Map<String, JsonDataUnion> entries = readEntries(path);
        if (entries.remove(name) == null) {
            return;
        }

        if (entries.isEmpty()) {
            jdb.deleteDocument(path);
        } else {
            jdb.set(path, entries.values());
        }
    }

    private Map<String, JsonDataUnion> readEntries(String path) throws IOException {
        Path file = new File(dataDirectory, path + ".json").toPath().normalize();
        if (!file.startsWith(dataDirectory.toPath().normalize())) {
            throw new IOException("Invalid hologram file path: " + path);
        }

        Map<String, JsonDataUnion> entries = new LinkedHashMap<>();
        if (Files.notExists(file)) {
            return entries;
        }

        JsonDataUnion[] records = jdb.get(path, JsonDataUnion[].class);
        if (records == null) {
            throw new IOException("Empty or unreadable file: " + file);
        }

        for (JsonDataUnion entry : records) {
            validateEntry(entry);

            String name = entry.hologram_data().name();
            if (entries.containsKey(name)) {
                throw new IOException("Duplicate hologram name: " + name);
            }
            entries.put(name, entry);
        }

        return entries;
    }

    private void validateEntry(JsonDataUnion entry) throws IOException {
        if (entry == null || entry.hologram_data() == null) {
            throw new IOException("Missing hologram_data");
        }

        JsonHologramData data = entry.hologram_data();
        String name = data.name();
        if (name == null || name.isBlank()) {
            throw new IOException("Missing hologram name");
        }

        if (data.type() == null) {
            throw new IOException("Missing or invalid hologram type for " + name);
        }
        if (data.location() == null || data.world_name() == null || data.world_name().isBlank()) {
            throw new IOException("Missing location or world for " + name);
        }
        if (data.visibility() == null) {
            throw new IOException("Missing or invalid visibility for " + name);
        }
        if (entry.display_data() == null || entry.display_data().billboard() == null) {
            throw new IOException("Missing or invalid display data for " + name);
        }

        switch (data.type()) {
            case TEXT -> validateTextData(name, entry.text_data());
            case ITEM -> {
                if (entry.item_data() == null || entry.item_data().item() == null) {
                    throw new IOException("Missing item for " + name);
                }
            }
            case BLOCK -> {
                if (entry.block_data() == null || entry.block_data().block_material() == null) {
                    throw new IOException("Missing block material for " + name);
                }
            }
        }
    }

    private void validateTextData(String name, JsonTextHologramData data) throws IOException {
        if (data == null || data.text() == null) {
            throw new IOException("Missing text for " + name);
        }
        if (data.text_alignment() == null) {
            throw new IOException("Missing or invalid text alignment for " + name);
        }

        for (String line : data.text()) {
            if (line == null) {
                throw new IOException("Null text line for " + name);
            }
        }
    }

    @Override
    public synchronized void invalidate(HologramData hologram) {
        invalidatedHolograms.add(hologram);
    }

    @Override
    public synchronized Collection<HologramData> loadAll(String path) {
        Map<String, HologramData> result = new LinkedHashMap<>();
        try {
            loadDirectory(path, result, false);
        } catch (IOException e) {
            FancyHolograms.get().getFancyLogger().error(e.getMessage(), ThrowableProperty.of(e));
        }
        return result.values();
    }

    public synchronized Collection<HologramData> loadAllStrict() throws IOException {
        Map<String, HologramData> result = new LinkedHashMap<>();
        loadDirectory("", result, true);
        return result.values();
    }

    private void loadDirectory(String path, Map<String, HologramData> result, boolean strict) throws IOException {
        File dir = new File(dataDirectory, path);
        if (Files.notExists(dir.toPath())) {
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            throw new IOException("Could not list hologram directory: " + dir);
        }

        for (File file : files) {
            String name = file.getName();
            if (name.startsWith(".")) {
                continue;
            }

            String relative = path.isEmpty() ? name : path + "/" + name;
            try {
                if (file.isDirectory()) {
                    loadDirectory(relative, result, strict);
                } else if (name.endsWith(".json")) {
                    loadFile(relative.substring(0, relative.length() - 5), result);
                }
            } catch (IOException | RuntimeException e) {
                String message = "Could not load " + file + ": " + e.getMessage();
                if (strict) {
                    throw new IOException(message, e);
                }
                FancyHolograms.get().getFancyLogger().error(message, ThrowableProperty.of(e));
            }
        }
    }

    private void loadFile(String path, Map<String, HologramData> result) throws IOException {
        Map<String, JsonDataUnion> entries = readEntries(path);
        String filename = new File(path).getName();
        // Keep intentionally disabled files hidden, but recover files created for names like _sign.
        if (filename.startsWith("_") && !entries.containsKey(filename) && !entries.containsKey(path)) {
            return;
        }

        Map<String, HologramData> loaded = new LinkedHashMap<>();
        for (JsonDataUnion entry : entries.values()) {
            String name = entry.hologram_data().name();
            if (result.containsKey(name)) {
                throw new IOException("Duplicate hologram name: " + name + " also in " + result.get(name).getFilePath() + ".json");
            }
            HologramData data = JsonAdapter.fromJson(entry);
            data.setFilePath(path);
            loaded.put(name, data);
        }
        // A bad entry must not partially load the file or overwrite an earlier valid record.
        result.putAll(loaded);
    }
}
