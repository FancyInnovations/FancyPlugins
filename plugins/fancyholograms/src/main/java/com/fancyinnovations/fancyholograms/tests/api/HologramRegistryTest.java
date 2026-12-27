package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.data.property.Visibility;
import com.fancyinnovations.fancyholograms.api.events.HologramsLoadEvent;
import com.fancyinnovations.fancyholograms.api.events.HologramsUnloadEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.trait.HologramTrait;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitClass;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestRegistry;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class HologramRegistryTest {

    private Path directory;
    private JsonStorage storage;
    private HologramRegistryImpl registry;
    private String name;
    private Hologram hologram;

    @FPBeforeEach
    public void setUp(Player player) throws IOException {
        directory = Files.createTempDirectory("fh-registry-test-");
        storage = new JsonStorage(directory.toFile());
        registry = new TestRegistry(storage);
        name = UUID.randomUUID().toString();
        hologram = createHologram(name, player);
    }

    @FPAfterEach
    public void tearDown(Player player) throws IOException {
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

    private Hologram createHologram(String name, Player player) {
        HologramData data = new TextHologramData(name, player.getLocation())
                .setPersistent(false)
                .setVisibility(Visibility.MANUAL);
        return new HologramMock(data);
    }

    @FPTest(name = "Registering a hologram adds it to the registry")
    public void testRegister(Player player) {
        expect(registry.register(hologram)).toBe(true);
        expect(registry.mustGet(name)).toBe(hologram);
    }

    @FPTest(name = "Unregistering a hologram removes it from the registry")
    public void testUnregister(Player player) {
        registry.register(hologram);
        expect(registry.unregister(hologram)).toBe(true);
        expect(registry.get(name).isEmpty()).toBe(true);
    }

    @FPTest(name = "Check if a hologram exists in the registry")
    public void testContains(Player player) {
        expect(registry.contains(name)).toBe(false);
        registry.register(hologram);
        expect(registry.contains(name)).toBe(true);
    }

    @FPTest(name = "Retrieve a hologram by name")
    public void testGet(Player player) {
        expect(registry.get(name).isEmpty()).toBe(true);
        registry.register(hologram);
        expect(registry.get(name).orElseThrow()).toBe(hologram);
    }

    @FPTest(name = "Retrieve all holograms from the registry")
    public void testGetAll(Player player) {
        Hologram second = createHologram(name + "-second", player);
        registry.register(hologram);
        registry.register(second);

        expect(Set.copyOf(registry.getAll())).toEqual(Set.of(hologram, second));
    }

    @FPTest(name = "Retrieve only persistent holograms from the registry")
    public void testGetAllPersistent(Player player) {
        Hologram persistent = createHologram(name + "-persistent", player);
        persistent.getData().setPersistent(true);
        registry.register(persistent);
        registry.register(hologram);

        expect(List.copyOf(registry.getAllPersistent())).toEqual(List.of(persistent));
    }

    @FPTest(name = "mustGet throws when a hologram does not exist")
    public void testMustGet(Player player) {
        Runnable lookup = () -> registry.mustGet(name);
        expect(lookup).toThrow(IllegalArgumentException.class);
        registry.register(hologram);
        expect(registry.mustGet(name)).toBe(hologram);
    }

    @FPTest(name = "Registering a duplicate name keeps the original hologram")
    public void testDuplicateRegistration(Player player) {
        registry.register(hologram);
        expect(registry.register(createHologram(name, player))).toBe(false);
        expect(registry.mustGet(name)).toBe(hologram);
        expect(registry.getAll().size()).toEqual(1);
    }

    @FPTest(name = "Unregistering an unknown hologram returns false")
    public void testUnregisterUnknownHologram(Player player) {
        expect(registry.unregister(hologram)).toBe(false);
        expect(registry.getAll().isEmpty()).toBe(true);
    }

    @FPTest(name = "Another instance with the same name cannot remove the original")
    public void testUnregisterDifferentInstance(Player player) {
        registry.register(hologram);
        expect(registry.unregister(createHologram(name, player))).toBe(false);
        expect(registry.mustGet(name)).toBe(hologram);
    }

    @FPTest(name = "Clearing the registry unregisters traits and preserves files")
    public void testClearRegistry(Player player) throws IOException {
        RecordingTrait trait = new RecordingTrait();
        hologram.getData().addTrait(trait);
        Hologram persistent = createHologram(name + "-persistent", player);
        persistent.getData().setPersistent(true);
        registry.register(hologram);
        registry.register(persistent);
        storage.saveBatchStrict(List.of(persistent.getData()));
        Path file = directory.resolve(persistent.getData().getFilePath() + ".json");
        String original = Files.readString(file);

        registry.clear();

        expect(registry.getAll().isEmpty()).toBe(true);
        expect(trait.unregisters).toEqual(1);
        expect(Files.readString(file)).toEqual(original);
    }

    @FPTest(name = "Unregistering removes online and offline viewers")
    public void testUnregisterRemovesViewers(Player player) {
        registry.register(hologram);
        hologram.setViewers(Set.of(player.getUniqueId(), UUID.randomUUID()));

        expect(registry.unregister(hologram)).toBe(true);
        expect(hologram.getViewers().isEmpty()).toBe(true);
    }

    @FPTest(name = "Failed registration removes the hologram and unregisters its traits")
    public void testFailedRegistration(Player player) {
        registry = new TestRegistry(storage) {
            @Override
            protected void refreshHologram(Hologram hologram) {
                throw new IllegalStateException("Refresh failed");
            }
        };
        RecordingTrait trait = new RecordingTrait();
        hologram.getData().addTrait(trait);

        Runnable register = () -> registry.register(hologram);
        expect(register).toThrow(IllegalStateException.class);
        expect(registry.contains(name)).toBe(false);
        expect(trait.unregisters).toEqual(1);
    }

    @FPTest(name = "Failed storage deletion keeps the hologram registered and visible")
    public void testFailedDeletion(Player player) {
        JsonStorage failingStorage = new JsonStorage(directory.toFile()) {
            @Override
            public boolean delete(HologramData data) {
                return false;
            }
        };
        registry = new TestRegistry(failingStorage);
        hologram.getData().setPersistent(true);
        registry.register(hologram);
        hologram.spawnTo(player);

        expect(registry.unregister(hologram)).toBe(false);
        expect(registry.mustGet(name)).toBe(hologram);
        expect(hologram.isViewer(player)).toBe(true);
    }

    @FPTest(name = "Load and unload events each fire once with the registered holograms")
    public void testLoadAndUnloadEvents(Player player) {
        List<Event> events = new ArrayList<>();
        registry = new TestRegistry(storage) {
            @Override
            protected void callEvent(Event event) {
                events.add(event);
            }
        };

        registry.register(hologram);
        registry.register(createHologram(name + "-second", player));
        registry.notifyLoaded();
        List<Hologram> previous = List.copyOf(registry.getAll());
        expect(previous.size()).toEqual(2);
        registry.unloadAll();
        registry.notifyUnloaded(previous);

        expect(events.size()).toEqual(2);
        expect(events.getFirst()).toBeInstanceOf(HologramsLoadEvent.class);
        expect(events.getLast()).toBeInstanceOf(HologramsUnloadEvent.class);
        HologramsLoadEvent loaded = (HologramsLoadEvent) events.getFirst();
        HologramsUnloadEvent unloaded = (HologramsUnloadEvent) events.getLast();
        expect(List.copyOf(loaded.getHolograms())).toEqual(previous);
        expect(List.copyOf(unloaded.getHolograms())).toEqual(previous);
    }

    @HologramTraitClass(traitName = "fh_registry_test")
    private static class RecordingTrait extends HologramTrait {
        private int unregisters;

        @Override
        public void onUnregister() {
            unregisters++;
        }
    }
}
