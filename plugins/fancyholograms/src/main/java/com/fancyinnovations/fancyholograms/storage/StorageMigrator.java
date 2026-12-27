package com.fancyinnovations.fancyholograms.storage;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import de.oliver.fancyanalytics.logger.ExtendedFancyLogger;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

public class StorageMigrator {

    public void migrate() {
        Path source = YamlHologramStorage.HOLOGRAMS_CONFIG_FILE;
        if (Files.notExists(source)) {
            return;
        }

        ExtendedFancyLogger logger = FancyHologramsPlugin.get().getFancyLogger();
        try {
            int count = migrate(source, JsonStorage.DATA_DIR.toPath());
            logger.info("Migrated " + count + " holograms to JSON and archived holograms.yml as holograms-old.yml");
        } catch (IOException | RuntimeException e) {
            logger.error("Could not migrate holograms.yml. Kept the original file: " + e.getMessage(), ThrowableProperty.of(e));
        }
    }

    public int migrate(Path source, Path directory) throws IOException {
        Path archive = source.resolveSibling("holograms-old.yml");
        Path target = directory.resolve("migrated");
        if (Files.exists(archive) || Files.exists(target)) {
            throw new IOException("Refusing to overwrite an existing holograms-old.yml or migrated directory");
        }

        Collection<HologramData> holograms = YamlHologramStorage.load(source);
        Set<String> names = getNames(holograms);
        checkForConflicts(directory, names);

        Files.createDirectories(directory);
        Path staging = Files.createTempDirectory(directory.getParent(), ".fh-migration-");
        try {
            JsonStorage storage = new JsonStorage(staging.toFile());
            storage.saveBatchStrict(holograms);

            Set<String> savedNames = getNames(storage.loadAllStrict());
            if (!savedNames.equals(names)) {
                throw new IOException("The converted holograms do not match the names in " + source);
            }

            Files.move(staging, target);
            archiveSource(source, archive, target, staging);
            return holograms.size();
        } finally {
            FileUtils.deleteDirectory(staging);
        }
    }

    private Set<String> getNames(Collection<HologramData> holograms) throws IOException {
        Set<String> names = new HashSet<>();
        for (HologramData hologram : holograms) {
            String name = hologram.getName();
            if (name.isBlank() || !names.add(name)) {
                throw new IOException("Empty or duplicate hologram name: " + name);
            }
        }
        return names;
    }

    private void checkForConflicts(Path directory, Set<String> names) throws IOException {
        JsonStorage storage = new JsonStorage(directory.toFile());
        for (HologramData existing : storage.loadAllStrict()) {
            if (names.contains(existing.getName())) {
                throw new IOException("Hologram already exists in JSON: " + existing.getName());
            }
        }
    }

    private void archiveSource(Path source, Path archive, Path target, Path staging) throws IOException {
        try {
            Files.move(source, archive);
        } catch (IOException e) {
            try {
                Files.move(target, staging);
            } catch (IOException rollbackError) {
                e.addSuppressed(rollbackError);
            }
            throw e;
        }
    }
}
