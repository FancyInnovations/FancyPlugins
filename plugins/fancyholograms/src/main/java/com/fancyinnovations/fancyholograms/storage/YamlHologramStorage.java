package com.fancyinnovations.fancyholograms.storage;

import com.fancyinnovations.fancyholograms.api.data.BlockHologramData;
import com.fancyinnovations.fancyholograms.api.data.DisplayHologramData;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class YamlHologramStorage {

    static final Path HOLOGRAMS_CONFIG_FILE = Path.of("plugins/FancyHolograms/holograms.yml");

    static List<HologramData> load(Path source) throws IOException {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.load(source.toFile());
        } catch (InvalidConfigurationException e) {
            throw new IOException("Invalid YAML in " + source, e);
        }

        if (config.getInt("version") != 2) {
            throw new IOException("Expected version 2 in " + source);
        }

        ConfigurationSection holograms = config.getConfigurationSection("holograms");
        if (holograms == null) {
            throw new IOException("Missing holograms section in " + source);
        }

        List<HologramData> data = new ArrayList<>();
        for (String name : holograms.getKeys(false)) {
            ConfigurationSection section = holograms.getConfigurationSection(name);
            if (section == null) {
                throw new IOException("Invalid section for hologram " + name);
            }

            data.add(readHologram(name, section));
        }
        return data;
    }

    private static HologramData readHologram(String name, ConfigurationSection section) throws IOException {
        validateLocation(name, section);

        HologramType type = HologramType.getByName(section.getString("type"));
        if (type == HologramType.TEXT && section.contains("text") && !section.isList("text")) {
            throw new IOException("Invalid text for hologram " + name);
        }
        if (type == HologramType.ITEM && section.contains("item") && !section.isItemStack("item")) {
            throw new IOException("Invalid item for hologram " + name);
        }

        Location location = new Location(null, 0, 0, 0);
        DisplayHologramData hologram = switch (type) {
            case TEXT -> new TextHologramData(name, location);
            case ITEM -> new ItemHologramData(name, location);
            case BLOCK -> new BlockHologramData(name, location);
            case null -> throw new IOException("Missing or invalid type for hologram " + name);
        };

        try {
            if (!hologram.read(section, name)) {
                throw new IOException("Could not read hologram " + name);
            }
        } catch (RuntimeException e) {
            throw new IOException("Could not read hologram " + name, e);
        }

        // A slash in a v2 name should not create a subdirectory.
        String fileName = name.replace('/', '-').replace('\\', '-');
        // JSON treats underscore files as disabled unless the filename matches a hologram name.
        if (fileName.startsWith("_") && !fileName.equals(name)) {
            fileName = "hologram" + fileName;
        }
        hologram.setFilePath(fileName);
        return hologram;
    }

    private static void validateLocation(String name, ConfigurationSection section) throws IOException {
        if (!(section.get("location.world") instanceof String world) || world.isBlank()) {
            throw new IOException("Missing or invalid location.world for hologram " + name);
        }

        for (String coordinate : List.of("x", "y", "z", "yaw", "pitch")) {
            String key = "location." + coordinate;
            if (section.contains(key) && !(section.get(key) instanceof Number)) {
                throw new IOException("Invalid " + key + " for hologram " + name);
            }
        }
    }
}
