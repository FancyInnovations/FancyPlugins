package com.fancyinnovations.fancyholograms.tests.commands;

import com.fancyinnovations.fancyholograms.api.data.BlockHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.events.HologramCreateEvent;
import com.fancyinnovations.fancyholograms.api.events.HologramDeleteEvent;
import com.fancyinnovations.fancyholograms.api.events.HologramEvent;
import com.fancyinnovations.fancyholograms.api.events.HologramUpdateEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import com.fancyinnovations.fancyholograms.commands.hologram.CopyCMD;
import com.fancyinnovations.fancyholograms.commands.hologram.CreateCMD;
import com.fancyinnovations.fancyholograms.commands.hologram.RemoveCMD;
import com.fancyinnovations.fancyholograms.commands.hologram.SelectCMD;
import com.fancyinnovations.fancyholograms.commands.hologram.TemplateCMD;
import com.fancyinnovations.fancyholograms.commands.hologram.edit.SetLineCMD;
import com.fancyinnovations.fancyholograms.config.FHConfiguration;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import com.fancyinnovations.fancyholograms.storage.json.JsonAdapter;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.storage.json.model.JsonDataUnion;
import com.fancyinnovations.fancyholograms.template.HologramTemplate;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import com.fancyinnovations.fancyholograms.tests.mocks.TestRegistry;
import com.fancyinnovations.fancyholograms.tests.mocks.TestScheduler;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import de.oliver.fancylib.translations.Translator;
import de.oliver.jdb.JDB;
import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.persistence.PersistentDataType;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class HologramCommandTest implements Listener {

    private final String name = "command-" + UUID.randomUUID();
    private final FHConfiguration config = new FHConfiguration();
    private final TestScheduler scheduler = new TestScheduler();
    private Path directory;
    private JsonStorage storage;
    private HologramRegistryImpl registry;
    private TestPlayer viewer;
    private BukkitCommandActor actor;
    private CreateCMD create;
    private SetLineCMD setLine;
    private HologramEvent cancelled;

    @FPBeforeEach
    public void setUp(Player player) throws IOException {
        viewer = new TestPlayer(player);
        actor = viewer.actor();
        directory = Files.createTempDirectory("fh-commands-");
        storage = new JsonStorage(directory.resolve("holograms").toFile());
        setSaveOnChange(true);
        registry = new TestRegistry(config, storage);
        create = new CreateCMD(registry);
        setLine = new SetLineCMD(registry);
    }

    @FPAfterEach
    public void tearDown(Player player) throws IOException {
        HandlerList.unregisterAll(this);
        scheduler.shutdownNow();
        try {
            if (registry != null) {
                registry.clear();
            }
        } finally {
            if (directory != null) {
                FileUtils.deleteDirectory(directory);
            }
        }
    }

    @FPTest(name = "Create infers the type from a template and saves the hologram at the player's position")
    public void testCreateFromTemplate(Player player) throws IOException {
        Location source = new Location(player.getWorld(), 10, 20, 30, 90, 45);
        BlockHologramData block = new BlockHologramData("source", source);
        block.setBlock(Material.GOLD_BLOCK);
        HologramTemplate template = HologramTemplate.of("reward", JsonAdapter.toUnion(block));

        create.create(actor, name, null, template);

        BlockHologramData created = registry.mustGet(name).getData(BlockHologramData.class);
        Location expected = viewer.player().getLocation();
        expected.setYaw(90);
        expected.setPitch(45);
        expect(created.getLocation()).toEqual(expected);
        expect(created.getBlock()).toEqual(Material.GOLD_BLOCK);
        expect(created.getFilePath()).toEqual(name);
        BlockHologramData saved = (BlockHologramData) storage.loadAllStrict().iterator().next();
        expect(saved.getName()).toEqual(name);
        expect(saved.getBlock()).toEqual(Material.GOLD_BLOCK);
    }

    @FPTest(name = "A conflicting type and template leave no hologram, file or selection")
    public void testTemplateTypeMismatch(Player player) throws IOException {
        create.create(actor, name, HologramType.ITEM, noticeTemplate());

        expect(viewer.messages().getLast()).toEqual(FancyHologramsPlugin.get().getTranslator()
                .translate("commands.hologram.create.template_type_mismatch")
                .withPrefix().replace("template", "notice").replace("type", "TEXT").buildComponent());
        expect(registry.contains(name)).toBe(false);
        expect(storage.loadAllStrict().isEmpty()).toBe(true);
        expect(viewer.player().getPersistentDataContainer().has(SelectCMD.SELECTED_HOLOGRAM_KEY)).toBe(false);
    }

    @FPTest(name = "Create saves the template text and reports missing traits and setup instructions")
    public void testTemplateFeedback(Player player) throws IOException {
        create.create(actor, name, HologramType.TEXT, noticeTemplate());

        expect(savedText()).toEqual(List.of("Welcome"));
        Translator translator = FancyHologramsPlugin.get().getTranslator();
        Component warning = translator.translate("commands.hologram.create.template_traits_failed")
                .withPrefix().replace("template", "notice").replace("traits", "fh_test_missing_trait").buildComponent();
        Component instructions = translator.translate("commands.hologram.create.template_instructions")
                .withPrefix().replace("template", "notice").buildComponent();
        expect(viewer.messages().contains(warning)).toBe(true);
        expect(viewer.messages().contains(instructions)).toBe(true);
    }

    @FPTest(name = "Template info shows the preview, required traits and setup instructions")
    public void testTemplateInfo(Player player) {
        TemplateCMD.INSTANCE.info(actor, noticeTemplate());

        Translator translator = FancyHologramsPlugin.get().getTranslator();
        String key = "commands.hologram.template.info.";
        expect(viewer.messages().getFirst()).toEqual(translator.translate(key + "header")
                .withPrefix().replace("template", "notice").buildComponent());
        Component line = translator.translate("commands.hologram.info.text_line").replace("line", "Welcome").buildComponent();
        Component traits = translator.translate(key + "traits").replace("traits", "fh_test_missing_trait").buildComponent();
        expect(viewer.messages().contains(line)).toBe(true);
        expect(viewer.messages().contains(traits)).toBe(true);
        expect(viewer.messages().getLast()).toEqual(translator.translate(key + "instructions_entry")
                .replace("instruction", "Edit the first line").buildComponent());
    }

    private HologramTemplate noticeTemplate() {
        JsonDataUnion data = JDB.GSON.fromJson("""
                {
                  "hologram_data": {"type": "TEXT", "traits": ["fh_test_missing_trait"]},
                  "text_data": {"text": ["Welcome"]},
                  "template_data": {"instructions": ["Edit the first line"]}
                }
                """, JsonDataUnion.class);
        return HologramTemplate.of("notice", data);
    }

    @FPTest(name = "Cancelling creation leaves no hologram, file or player selection")
    public void testCancelledCreation(Player player) throws IOException {
        cancelEvent(HologramCreateEvent.class);
        create.create(actor, name, HologramType.TEXT, null);

        expect(cancelled).toBeDefined();
        expect(viewer.messages().getLast()).toEqual(FancyHologramsPlugin.get().getTranslator()
                .translate("commands.hologram.create.canceled").withPrefix().buildComponent());
        expect(registry.contains(name)).toBe(false);
        expect(storage.loadAllStrict().isEmpty()).toBe(true);
        expect(actor.requirePlayer().getPersistentDataContainer().has(SelectCMD.SELECTED_HOLOGRAM_KEY)).toBe(false);
    }

    @FPTest(name = "Create and copy do not save or select a hologram when registration fails")
    public void testRejectedRegistration(Player player) throws IOException {
        TestRegistry rejectingRegistry = new TestRegistry(config, storage) {
            @Override
            public boolean register(Hologram hologram) {
                return false;
            }
        };
        Hologram source = registry.create(new TextHologramData("source", player.getLocation()));

        new CreateCMD(rejectingRegistry).create(actor, name, HologramType.TEXT, null);
        new CopyCMD(rejectingRegistry).copy(actor, source, name);

        Component duplicate = FancyHologramsPlugin.get().getTranslator()
                .translate("commands.hologram.create.already_exists")
                .withPrefix()
                .replace("name", name)
                .buildComponent();
        expect(viewer.messages()).toEqual(List.of(duplicate, duplicate));
        expect(storage.loadAllStrict().isEmpty()).toBe(true);
        expect(actor.requirePlayer().getPersistentDataContainer().has(SelectCMD.SELECTED_HOLOGRAM_KEY)).toBe(false);
    }

    @FPTest(name = "Cancelling a text edit preserves the original data in memory and on disk")
    public void testCancelledModification(Player player) throws IOException {
        create.create(actor, name, HologramType.TEXT, null);
        Hologram hologram = registry.mustGet(name);
        List<String> original = List.copyOf(hologram.getData(TextHologramData.class).getText());
        cancelEvent(HologramUpdateEvent.class);

        setLine.setLine(actor, hologram, 1, "Changed");

        HologramUpdateEvent update = (HologramUpdateEvent) cancelled;
        expect(update).toBeDefined();
        expect(update.getModification()).toBe(HologramUpdateEvent.HologramModification.TEXT);
        expect(((TextHologramData) update.getUpdatedData()).getText()).toEqual(List.of("Changed"));
        expect(hologram.getData(TextHologramData.class).getText()).toEqual(original);
        expect(savedText()).toEqual(original);
    }

    @FPTest(name = "Creation selects the hologram and scheduled removal deletes its file and registration")
    public void testRemoveHologram(Player player) throws IOException {
        create.create(actor, name, HologramType.TEXT, null);
        Hologram hologram = registry.mustGet(name);
        String selection = actor.requirePlayer().getPersistentDataContainer()
                .get(SelectCMD.SELECTED_HOLOGRAM_KEY, PersistentDataType.STRING);
        expect(selection).toEqual(name);

        new RemoveCMD(registry, scheduler).remove(actor, hologram);
        expect(scheduler.pendingTasks()).toEqual(1);
        expect(registry.mustGet(name)).toBe(hologram);
        Path file = directory.resolve("holograms").resolve(name + ".json");
        expect(Files.isRegularFile(file)).toBe(true);

        scheduler.runNext();
        expect(scheduler.pendingTasks()).toEqual(0);
        expect(registry.contains(name)).toBe(false);
        expect(Files.notExists(file)).toBe(true);
        expect(storage.loadAllStrict().isEmpty()).toBe(true);
    }

    @FPTest(name = "Cancelling deletion preserves the registered hologram and its file")
    public void testCancelledDeletion(Player player) throws IOException {
        create.create(actor, name, HologramType.TEXT, null);
        Hologram hologram = registry.mustGet(name);
        List<String> original = savedText();
        cancelEvent(HologramDeleteEvent.class);

        new RemoveCMD(registry, scheduler).remove(actor, hologram);

        expect(cancelled).toBeDefined();
        expect(scheduler.pendingTasks()).toEqual(0);
        expect(registry.mustGet(name)).toBe(hologram);
        expect(savedText()).toEqual(original);
    }

    @FPTest(name = "Creating and editing holograms respects save on change")
    public void testSaveOnChanged(Player player) throws IOException {
        setSaveOnChange(false);
        create.create(actor, name, HologramType.TEXT, null);
        Hologram first = registry.mustGet(name);
        expect(storage.loadAllStrict().isEmpty()).toBe(true);
        setLine.setLine(actor, first, 1, "Unsaved");
        expect(first.getData(TextHologramData.class).getText()).toEqual(List.of("Unsaved"));
        expect(storage.loadAllStrict().isEmpty()).toBe(true);

        registry.clear();
        setSaveOnChange(true);
        create.create(actor, name, HologramType.TEXT, null);
        Hologram second = registry.mustGet(name);
        expect(savedText()).toEqual(second.getData(TextHologramData.class).getText());
        setLine.setLine(actor, second, 1, "Saved");
        expect(savedText()).toEqual(List.of("Saved"));
    }

    private void setSaveOnChange(boolean enabled) throws IOException {
        Path file = directory.resolve("config.yml");
        Files.writeString(file, "settings:\n  saving:\n    save_on_changed: " + enabled);
        config.init(file.toString());
    }

    private List<String> savedText() throws IOException {
        return ((TextHologramData) storage.loadAllStrict().iterator().next()).getText();
    }

    private void cancelEvent(Class<? extends HologramEvent> type) {
        Bukkit.getPluginManager().registerEvent(type, this, EventPriority.NORMAL, (listener, event) -> {
            HologramEvent hologramEvent = (HologramEvent) event;
            if (hologramEvent.getHologram().getData().getName().equals(name)) {
                hologramEvent.setCancelled(true);
                cancelled = hologramEvent;
            }
        }, FancyHologramsPlugin.get());
    }
}
