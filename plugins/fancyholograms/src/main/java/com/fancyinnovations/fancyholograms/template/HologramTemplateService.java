package com.fancyinnovations.fancyholograms.template;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitRegistry;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitTrait;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.storage.json.JsonAdapter;
import com.fancyinnovations.fancyholograms.storage.json.model.JsonDataUnion;
import com.fancyinnovations.fancyholograms.storage.json.model.JsonHologramData;
import com.fancyinnovations.fancyholograms.storage.json.model.JsonTemplateData;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import de.oliver.jdb.JDB;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Stores the hologram templates, each in its own JSON file. The name of the file is the ID of the template.
 */
public class HologramTemplateService {

    private static final File TEMPLATES_FOLDER = new File("plugins/FancyHolograms/data/templates");
    private static final Pattern ID_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]*");

    private static final List<String> BUILT_IN_TEMPLATES = List.of(
            "welcome",
            "leaderboard",
            "server_selector",
            "player_stats",
            "server_info",
            "server_rules",
            "crate",
            "shop",
            "countdown",
            "socials",
            "announcement",
            "vote",
            "marker",
            "rotating_item"
    );

    private final File templatesFolder;
    private final File traitsFolder;
    private final JDB jdb;

    // IDs are case-insensitive, because the file names are on some operating systems
    private volatile NavigableMap<String, HologramTemplate> templates = Collections.emptyNavigableMap();

    public HologramTemplateService() {
        this(TEMPLATES_FOLDER);
    }

    public HologramTemplateService(File templatesFolder) {
        this.templatesFolder = templatesFolder;
        this.traitsFolder = new File(templatesFolder.getParentFile(), "traits");
        this.jdb = new JDB(templatesFolder.getPath());
    }

    public static boolean isValidId(@NotNull String id) {
        return ID_PATTERN.matcher(id).matches();
    }

    /**
     * Loads all templates from the templates folder and replaces the currently loaded ones.
     * The built-in templates are installed if the folder does not exist yet.
     *
     * @return the names of the files that could not be loaded
     */
    public List<String> load() {
        synchronized (FancyHologramsPlugin.get().getStorage()) {
            if (!templatesFolder.exists()) {
                installBuiltInTemplates();
            }

            NavigableMap<String, HologramTemplate> loaded = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            List<String> failed = new ArrayList<>();

            File[] files = templatesFolder.listFiles(File::isFile);
            if (files == null) {
                files = new File[0];
            }
            Arrays.sort(files);

            for (File file : files) {
                String fileName = file.getName();

                // Skip hidden files
                if (fileName.startsWith(".") || fileName.startsWith("_")) {
                    continue;
                }

                try {
                    HologramTemplate template = loadFile(fileName);
                    HologramTemplate existing = loaded.putIfAbsent(template.getId(), template);
                    if (existing != null) {
                        throw new IllegalArgumentException("a template with the ID '" + existing.getId() + "' already exists");
                    }
                } catch (IOException | RuntimeException e) {
                    failed.add(fileName);
                    FancyHologramsPlugin.get().getFancyLogger().error("Failed to load hologram template " + fileName + ": " + e.getMessage(), ThrowableProperty.of(e));
                }
            }

            templates = loaded;
            return failed;
        }
    }

    private HologramTemplate loadFile(String fileName) throws IOException {
        if (!fileName.endsWith(".json")) {
            throw new IllegalArgumentException("the file is not a JSON file");
        }

        String id = fileName.substring(0, fileName.length() - ".json".length());
        if (!isValidId(id)) {
            throw new IllegalArgumentException("the file name may only contain letters, numbers, underscores and hyphens");
        }

        JsonElement json = jdb.get(id, JsonElement.class);

        // Hologram files contain a list of holograms, allow them to be used as a template
        if (json instanceof JsonArray holograms) {
            if (holograms.size() != 1) {
                throw new IllegalArgumentException("a template must contain exactly one hologram");
            }
            json = holograms.get(0);
        }

        return HologramTemplate.of(id, JDB.GSON.fromJson(json, JsonDataUnion.class));
    }

    private void installBuiltInTemplates() {
        try {
            Files.createDirectories(templatesFolder.toPath());

            for (String id : BUILT_IN_TEMPLATES) {
                try (InputStream resource = getClass().getResourceAsStream("/templates/" + id + ".json")) {
                    if (resource == null) {
                        throw new IOException("Could not find built-in template " + id);
                    }
                    Files.copy(resource, getFile(id).toPath());
                }
            }
        } catch (IOException e) {
            FancyHologramsPlugin.get().getFancyLogger().error("Failed to install the built-in hologram templates", ThrowableProperty.of(e));
        }
    }

    public Collection<HologramTemplate> getAll() {
        return Collections.unmodifiableCollection(templates.values());
    }

    public Optional<HologramTemplate> get(@NotNull String id) {
        return Optional.ofNullable(templates.get(id));
    }

    /**
     * @return true if the template is loaded, or if there is a file for it that could not be loaded
     */
    public boolean exists(@NotNull String id) {
        return templates.containsKey(id) || getFile(id).exists();
    }

    /**
     * Saves a hologram, including its traits, as a new template.
     *
     * @param id a {@link #isValidId(String) valid} ID that does not {@link #exists(String) exist} yet
     * @throws IOException if the template could not be written
     */
    public void save(@NotNull String id, @NotNull Hologram hologram) throws IOException {
        if (!isValidId(id) || exists(id)) {
            throw new IllegalArgumentException("Invalid or existing template ID: " + id);
        }

        synchronized (FancyHologramsPlugin.get().getStorage()) {
            HologramTemplate template = createTemplate(id, hologram);

            try {
                jdb.set(id, template.toJson());
            } catch (IOException e) {
                Files.deleteIfExists(getFile(id).toPath());
                throw e;
            }

            NavigableMap<String, HologramTemplate> updated = new TreeMap<>(templates);
            updated.put(id, template);
            templates = updated;
        }
    }

    private HologramTemplate createTemplate(String id, Hologram hologram) throws IOException {
        HologramData data = hologram.getData();
        JsonDataUnion union = JsonAdapter.toUnion(data);
        JsonHologramData hologramData = union.hologram_data();

        // Traits that are not registered can not be created from their name
        List<String> traits = hologramData.traits().stream()
                .filter(trait -> FancyHologramsPlugin.get().getTraitRegistry().getTrait(trait) != null)
                .toList();

        data.getTraitTrait().save();
        Map<String, JsonElement> traitData = new HashMap<>();
        for (String trait : traits) {
            File folder = new File(traitsFolder, trait);
            JsonElement configuration = new JDB(folder.getPath()).get(data.getName(), JsonElement.class);
            if (configuration != null) {
                traitData.put(trait, configuration);
            }
        }

        return HologramTemplate.of(id, new JsonDataUnion(
                new JsonHologramData(
                        hologramData.name(),
                        hologramData.type(),
                        hologramData.location(),
                        hologramData.world_name(),
                        hologramData.visibility_distance(),
                        hologramData.visibility(),
                        hologramData.linked_npc_name(),
                        traits
                ),
                union.display_data(),
                union.text_data(),
                union.item_data(),
                union.block_data(),
                traitData.isEmpty() ? null : new JsonTemplateData(null, null, traitData)
        ));
    }

    /**
     * Removes a template and deletes its file.
     *
     * @throws IOException if the file could not be deleted
     */
    public void remove(@NotNull HologramTemplate template) throws IOException {
        synchronized (FancyHologramsPlugin.get().getStorage()) {
            Files.deleteIfExists(getFile(template.getId()).toPath());

            NavigableMap<String, HologramTemplate> updated = new TreeMap<>(templates);
            updated.remove(template.getId());
            templates = updated;
        }
    }

    /**
     * Attaches the traits of a template, including their configuration, to a hologram that was created from it.
     *
     * @return the names of the traits that could not be attached
     */
    public List<String> attachTraits(@NotNull HologramTemplate template, @NotNull Hologram hologram) {
        HologramTraitTrait traitTrait = hologram.getData().getTraitTrait();
        List<String> failed = new ArrayList<>();

        for (String traitName : template.getTraits()) {
            HologramTraitRegistry.TraitInfo trait = FancyHologramsPlugin.get().getTraitRegistry().getTrait(traitName);
            if (trait == null) {
                failed.add(traitName);
                FancyHologramsPlugin.get().getFancyLogger().warn("Trait " + traitName + " of template " + template.getId() + " is not registered");
                continue;
            }

            try {
                synchronized (FancyHologramsPlugin.get().getStorage()) {
                    attachTrait(template, hologram.getData(), trait);
                }
            } catch (IOException | RuntimeException | LinkageError e) { // LinkageError: a required plugin is not installed
                FancyHologramsPlugin.get().getFancyLogger().error("Failed to attach trait " + traitName + " of template " + template.getId(), ThrowableProperty.of(e));
            }

            if (!traitTrait.isTraitAttached(trait.clazz())) {
                failed.add(traitName);
            }
        }

        return failed;
    }

    private void attachTrait(HologramTemplate template, HologramData data, HologramTraitRegistry.TraitInfo trait) throws IOException {
        if (data.getTraitTrait().isTraitAttached(trait.clazz())) {
            return;
        }

        JsonElement configuration = template.getTraitConfiguration(trait.name());
        if (configuration == null) {
            data.addTrait(trait.clazz());
            return;
        }

        // Traits read their settings during attachment. Undo the write if attachment fails or is cancelled.
        File folder = new File(traitsFolder, trait.name());
        Path file = new File(folder, data.getName() + ".json").toPath();
        byte[] previous = Files.notExists(file) ? null : Files.readAllBytes(file);
        new JDB(folder.getPath()).set(data.getName(), configuration);
        try {
            data.addTrait(trait.clazz());
        } finally {
            if (!data.getTraitTrait().isTraitAttached(trait.clazz())) {
                if (previous == null) {
                    Files.deleteIfExists(file);
                } else {
                    Files.write(file, previous);
                }
            }
        }
    }

    private File getFile(String id) {
        return new File(templatesFolder, id + ".json");
    }
}
