package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.animation.AnimationAxis;
import com.fancyinnovations.fancyholograms.animation.AnimationDirection;
import com.fancyinnovations.fancyholograms.animation.AnimationPreset;
import com.fancyinnovations.fancyholograms.animation.AnimationSettings;
import com.fancyinnovations.fancyholograms.api.FancyHolograms;
import com.fancyinnovations.fancyholograms.api.data.BlockHologramData;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.data.property.Visibility;
import com.fancyinnovations.fancyholograms.api.events.HologramTraitAttachedEvent;
import com.fancyinnovations.fancyholograms.api.trait.HologramTrait;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitClass;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import com.fancyinnovations.fancyholograms.storage.json.JsonAdapter;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestRegistry;
import com.fancyinnovations.fancyholograms.tests.mocks.TestScheduler;
import com.fancyinnovations.fancyholograms.trait.builtin.AnimationTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.FileContentTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.MultiplePagesTrait;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import de.oliver.jdb.JDB;
import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static de.oliver.plugintests.Expectable.expect;

public class HologramTraitTest {

    private final TestScheduler scheduler = new TestScheduler();
    private Path directory;
    private HologramRegistryImpl registry;
    private TextHologramData data;
    private HologramMock hologram;

    @FPBeforeEach
    public void setUp(Player player) throws IOException {
        directory = Files.createTempDirectory("fh-traits-");
        registry = new TestRegistry(new JsonStorage(directory.toFile()));
        data = new TextHologramData("traits-" + UUID.randomUUID(), player.getLocation());
        data.setPersistent(false).setVisibility(Visibility.MANUAL);
        hologram = new HologramMock(data);
    }

    @FPAfterEach
    public void tearDown(Player player) throws IOException {
        try {
            if (registry != null) {
                registry.clear();
            }
        } finally {
            scheduler.shutdownNow();
            if (directory != null) {
                FileUtils.deleteDirectory(directory);
            }
        }
    }

    @FPTest(name = "Traits attach before registration, then load, register and unregister in order")
    public void testTraitLifecycle(Player player) {
        RecordingTrait trait = new RecordingTrait();
        data.addTrait(trait);
        expect(trait.calls).toEqual(List.of("attach"));
        expect(trait.getHologram()).toBe(hologram);

        expect(registry.register(hologram)).toBe(true);
        expect(trait.calls).toEqual(List.of("attach", "load", "register"));
        registry.clear();
        expect(trait.calls).toEqual(List.of("attach", "load", "register", "unregister"));
    }

    @FPTest(name = "Repeated registration keeps a single page timer and does not restart the cycle")
    public void testTraitRegistrationTwice(Player player) {
        RecordingTrait recording = new RecordingTrait();
        MultiplePagesTrait pages = new TestPages();
        pages.setCycleDelay(250);
        data.addTrait(recording).addTrait(pages);
        expect(scheduler.pendingTasks()).toEqual(0);
        expect(registry.register(hologram)).toBe(true);
        expect(scheduler.pendingTasks()).toEqual(1);
        expect(scheduler.initialDelay(TimeUnit.MILLISECONDS)).toEqual(0L);
        expect(scheduler.interval(TimeUnit.MILLISECONDS)).toEqual(250L);
        expect(scheduler.isFixedDelay()).toBe(true);
        scheduler.runNext();
        expect(data.getText()).toEqual(pages.getPages().getFirst().lines());

        expect(registry.register(hologram)).toBe(false);
        data.getTraitTrait().onRegister();
        expect(recording.calls).toEqual(List.of("attach", "load", "register"));
        expect(scheduler.pendingTasks()).toEqual(1);
        scheduler.runNext();
        expect(pages.getCurrentPageIndex()).toEqual(1);
        expect(data.getText()).toEqual(pages.getPages().get(1).lines());
    }

    @FPTest(name = "Re-registering the same hologram resumes updates without attaching twice")
    public void testTraitReRegistration(Player player) {
        RecordingTrait recording = new RecordingTrait();
        MultiplePagesTrait pages = new TestPages();
        data.addTrait(recording).addTrait(pages);
        expect(registry.register(hologram)).toBe(true);
        scheduler.runNext();
        registry.clear();
        expect(scheduler.pendingTasks()).toEqual(0);

        data.setText(List.of("Paused"));
        pages.setCurrentPageIndex(1);
        expect(scheduler.pendingTasks()).toEqual(0);
        expect(registry.register(hologram)).toBe(true);
        expect(recording.calls).toEqual(List.of("attach", "load", "register", "unregister", "load", "register"));
        expect(scheduler.pendingTasks()).toEqual(1);
        scheduler.runNext();
        expect(data.getText()).toEqual(pages.getPages().get(1).lines());
    }

    @FPTest(name = "A failed load preserves the trait name and lets other traits register")
    public void testTraitLoadFailure(Player player) {
        RecordingTrait broken = new BrokenLoadTrait();
        RecordingTrait healthy = new RecordingTrait();
        data.addTrait(broken).addTrait(healthy);
        expect(registry.register(hologram)).toBe(true);

        expect(broken.calls).toEqual(List.of("attach", "load", "unregister"));
        expect(broken.getHologram()).toBeNull();
        expect(data.getTraitTrait().getTraits().contains(broken)).toBe(false);
        expect(JsonAdapter.hologramDataToJson(data).traits().contains(broken.getName())).toBe(true);
        expect(healthy.calls).toEqual(List.of("attach", "load", "register"));
        registry.clear();
        expect(healthy.calls).toEqual(List.of("attach", "load", "register", "unregister"));
        expect(broken.calls).toEqual(List.of("attach", "load", "unregister"));
    }

    @FPTest(name = "Cancelling a trait attachment prevents initialization and persistence")
    public void testCancelledTraitAttachment(Player player) {
        expect(registry.register(hologram)).toBe(true);
        RecordingTrait trait = new RecordingTrait();
        Listener listener = new Listener() {
            @EventHandler
            public void onAttach(HologramTraitAttachedEvent event) {
                if (event.getHologram() == hologram && event.getTrait() == trait) {
                    event.setCancelled(true);
                }
            }
        };

        try {
            Bukkit.getPluginManager().registerEvents(listener, FancyHolograms.get().getPlugin());
            data.addTrait(trait);
        } finally {
            HologramTraitAttachedEvent.getHandlerList().unregister(listener);
        }

        expect(trait.calls.isEmpty()).toBe(true);
        expect(trait.getHologram()).toBeNull();
        expect(data.getTraitTrait().getTraits().contains(trait)).toBe(false);
        expect(JsonAdapter.hologramDataToJson(data).traits().contains(trait.getName())).toBe(false);
    }

    @FPTest(name = "Text traits reject both item and block holograms")
    public void testInvalidTraitHologramType(Player player) {
        ItemHologramData item = new ItemHologramData("trait-item", player.getLocation());
        BlockHologramData block = new BlockHologramData("trait-block", player.getLocation());
        for (HologramData target : List.of(item, block)) {
            target.setPersistent(false);
            new HologramMock(target);
            for (HologramTrait trait : List.of(new TestPages(), new TestFileContent())) {
                expect((Runnable) () -> target.addTrait(trait)).toThrow(IllegalStateException.class);
                expect(trait.getHologram()).toBeNull();
                expect(target.getTraitTrait().getTraits().contains(trait)).toBe(false);
                expect(target.getTraitTrait().getStoredTraitNames().contains(trait.getName())).toBe(false);
            }
        }
        expect(scheduler.pendingTasks()).toEqual(0);
    }

    @FPTest(name = "Page and file settings survive saving and loading fresh trait instances")
    public void testTraitConfigurationPersistence(Player player) {
        MultiplePagesTrait pages = new TestPages();
        FileContentTrait file = new TestFileContent();
        data.addTrait(pages).addTrait(file);
        pages.setMode(MultiplePagesTrait.Mode.MANUAL);
        pages.setCycleDelay(725);
        pages.setLines(1, List.of("Custom page", "Second line"));
        file.setFilePath(directory.resolve("lines.txt").toString());
        file.setRefreshInterval(-1);

        data.setPersistent(true);
        pages.save();
        file.save();
        data.getTraitTrait().removeTrait(pages);
        data.getTraitTrait().removeTrait(file);

        MultiplePagesTrait restoredPages = new TestPages();
        FileContentTrait restoredFile = new TestFileContent();
        data.addTrait(restoredPages).addTrait(restoredFile);
        restoredPages.load();
        restoredFile.load();
        expect(restoredPages.getMode()).toBe(MultiplePagesTrait.Mode.MANUAL);
        expect(restoredPages.getCycleDelay()).toEqual(725L);
        expect(restoredPages.getPages()).toEqual(pages.getPages());
        expect(restoredFile.getConfig()).toEqual(file.getConfig());
        expect(scheduler.pendingTasks()).toEqual(0);
    }

    @FPTest(name = "Animation settings stay separate across presets and survive reattachment while paused")
    public void testAnimationPersistence(Player player) {
        data.setPersistent(true);
        AnimationTrait trait = new TestAnimation();
        data.addTrait(trait);
        expect(registry.register(hologram)).toBe(true);
        expect(Files.isRegularFile(directory.resolve(trait.getName()).resolve(data.getName() + ".json"))).toBe(true);
        expect(trait.getPreset()).toBe(AnimationPreset.FLOAT);
        expect(trait.isPaused()).toBe(false);

        AnimationSettings floating = trait.getSettings().withHeight(1.25).withDuration(1500);
        trait.setSettings(floating);
        trait.setPaused(true);
        trait.setPreset(AnimationPreset.ROTATION);
        expect(trait.getSettings()).toEqual(AnimationPreset.ROTATION.getDefaultSettings());
        AnimationSettings rotation = trait.getSettings().withAxis(AnimationAxis.X).withDirection(AnimationDirection.NEGATIVE);
        trait.setSettings(rotation);

        data.getTraitTrait().removeTrait(trait);
        AnimationTrait restored = new TestAnimation();
        data.addTrait(restored);
        expect(restored.isPaused()).toBe(true);
        expect(restored.getPreset()).toBe(AnimationPreset.ROTATION);
        expect(restored.getSettings()).toEqual(rotation);
        restored.setPreset(AnimationPreset.FLOAT);
        expect(restored.getSettings()).toEqual(floating);
        expect(restored.isPaused()).toBe(true);
    }

    @FPTest(name = "Malformed and empty animation files survive registration and later saves")
    public void testBrokenAnimationConfig(Player player) throws IOException {
        data.setPersistent(true);
        for (String contents : List.of("{\"paused\":true,\"settings\":{", "", "null")) {
            AnimationTrait trait = new TestAnimation();
            Path folder = Files.createDirectories(directory.resolve(trait.getName()));
            Path file = Files.writeString(folder.resolve(data.getName() + ".json"), contents);

            data.addTrait(trait);
            expect(registry.register(hologram)).toBe(true);
            expect(trait.getHologram()).toBeNull();
            expect(data.getTraitTrait().getStoredTraitNames()).toEqual(List.of(trait.getName()));
            data.getTraitTrait().save();
            expect(Files.readString(file)).toEqual(contents);
            registry.clear();
        }
    }

    @FPTest(name = "An unreadable animation configuration disables only the animation trait")
    public void testUnreadableAnimationConfig(Player player) throws IOException {
        data.setPersistent(true);
        AnimationTrait trait = new TestAnimation();
        Path file = directory.resolve(trait.getName()).resolve(data.getName() + ".json");
        Files.createDirectories(file);

        data.addTrait(trait);
        expect(registry.register(hologram)).toBe(true);
        expect(trait.getHologram()).toBeNull();
        expect(Files.isDirectory(file)).toBe(true);
    }

    @FPTest(name = "Loading partial animation settings repairs invalid values and preserves valid overrides")
    public void testPartialAnimationSettings(Player player) throws IOException {
        AnimationTrait trait = new TestAnimation();
        Path folder = Files.createDirectories(directory.resolve(trait.getName()));
        Files.writeString(folder.resolve(data.getName() + ".json"), """
                {
                  "paused": true,
                  "settings": {
                    "FLOAT": {"height": 2.5, "duration": 1},
                    "BOUNCE": {"delay": 750, "height": -1}
                  }
                }
                """);

        data.addTrait(trait);
        expect(registry.register(hologram)).toBe(true);
        expect(trait.getPreset()).toBe(AnimationPreset.FLOAT);
        expect(trait.isPaused()).toBe(true);
        expect(trait.getSettings()).toEqual(AnimationPreset.FLOAT.getDefaultSettings().withHeight(2.5));
        trait.setPreset(AnimationPreset.BOUNCE);
        expect(trait.getSettings()).toEqual(AnimationPreset.BOUNCE.getDefaultSettings().withDelay(750));
        trait.setPreset(AnimationPreset.PULSE);
        expect(trait.getSettings()).toEqual(AnimationPreset.PULSE.getDefaultSettings());
    }

    @FPTest(name = "Invalid animation settings leave the current and saved settings unchanged")
    public void testInvalidAnimationSettings(Player player) {
        AnimationTrait trait = new TestAnimation();
        data.addTrait(trait);
        trait.setPreset(AnimationPreset.PULSE);
        AnimationSettings valid = trait.getSettings().withMinScale(0.5).withMaxScale(2);
        trait.setSettings(valid);

        for (AnimationSettings invalid : List.of(
                valid.withMinScale(3),
                valid.withMaxScale(Double.POSITIVE_INFINITY),
                valid.withDuration(AnimationSettings.MIN_DURATION - 1),
                valid.withDuration(AnimationSettings.MAX_DURATION + 1),
                valid.withHeight(1)
        )) {
            expect((Runnable) () -> trait.setSettings(invalid)).toThrow(IllegalArgumentException.class);
            expect(trait.getSettings()).toEqual(valid);
        }
        trait.load();
        expect(trait.getSettings()).toEqual(valid);
    }

    @FPTest(name = "Manual pages display the selected page and reflect edits without cycling")
    public void testMultiplePagesManualMode(Player player) {
        MultiplePagesTrait pages = new TestPages();
        pages.setMode(MultiplePagesTrait.Mode.MANUAL);
        data.addTrait(pages);
        expect(registry.register(hologram)).toBe(true);
        scheduler.runPending();
        expect(data.getText()).toEqual(pages.getPages().getFirst().lines());
        expect(scheduler.pendingTasks()).toEqual(0);

        pages.setCurrentPageIndex(1);
        scheduler.runPending();
        expect(data.getText()).toEqual(pages.getPages().get(1).lines());
        List<String> lines = new ArrayList<>(List.of("Edited", "Page two"));
        pages.setLines(1, lines);
        lines.clear();
        scheduler.runPending();
        expect(pages.getCurrentPageIndex()).toEqual(1);
        expect(data.getText()).toEqual(List.of("Edited", "Page two"));
        expect(scheduler.pendingTasks()).toEqual(0);
    }

    @FPTest(name = "Invalid indexes, empty pages and non-positive delays leave the active cycle intact")
    public void testMultiplePagesInvalidValues(Player player) {
        MultiplePagesTrait pages = new TestPages();
        data.addTrait(pages);
        expect(registry.register(hologram)).toBe(true);
        List<MultiplePagesTrait.Page> original = List.copyOf(pages.getPages());
        long delay = pages.getCycleDelay();
        for (int index : List.of(-1, original.size())) {
            expect((Runnable) () -> pages.setCurrentPageIndex(index)).toThrow(IndexOutOfBoundsException.class);
            expect((Runnable) () -> pages.setLines(index, List.of("Invalid"))).toThrow(IndexOutOfBoundsException.class);
        }
        expect((Runnable) () -> pages.setCycleDelay(0)).toThrow(IllegalArgumentException.class);
        expect((Runnable) () -> pages.setCycleDelay(-1)).toThrow(IllegalArgumentException.class);
        expect((Runnable) () -> new MultiplePagesTrait.Configuration(pages.getMode(), delay, List.of()))
                .toThrow(IllegalArgumentException.class);

        expect(pages.getCurrentPageIndex()).toEqual(0);
        expect(pages.getPages()).toEqual(original);
        expect(pages.getCycleDelay()).toEqual(delay);
        expect(scheduler.pendingTasks()).toEqual(1);
        expect(scheduler.interval(TimeUnit.MILLISECONDS)).toEqual(delay);
        scheduler.runNext();
        expect(data.getText()).toEqual(original.getFirst().lines());
    }

    @FPTest(name = "File refresh reads edits and disabling the interval leaves only explicit updates")
    public void testFileContentRefresh(Player player) throws IOException {
        Path path = Files.writeString(directory.resolve("lines.txt"), "First\nSecond");
        FileContentTrait file = new TestFileContent();
        data.addTrait(file);
        expect(registry.register(hologram)).toBe(true);
        expect(scheduler.pendingTasks()).toEqual(0);

        file.setFilePath(path.toString());
        file.setRefreshInterval(250);
        expect(scheduler.pendingTasks()).toEqual(1);
        expect(scheduler.interval(TimeUnit.MILLISECONDS)).toEqual(250L);
        scheduler.runNext();
        expect(data.getText()).toEqual(List.of("First", "Second"));
        Files.writeString(path, "Changed");
        scheduler.runNext();
        expect(data.getText()).toEqual(List.of("Changed"));

        file.setRefreshInterval(-1);
        scheduler.runPending();
        expect(scheduler.pendingTasks()).toEqual(0);
        Files.writeString(path, "Manual");
        file.updateHologram();
        scheduler.runPending();
        expect(data.getText()).toEqual(List.of("Manual"));
        expect(scheduler.pendingTasks()).toEqual(0);
    }

    @FPTest(name = "A missing file preserves the previous display and refresh resumes after recovery")
    public void testFileContentMissingFile(Player player) throws IOException {
        Path path = Files.writeString(directory.resolve("lines.txt"), "Last good value");
        FileContentTrait file = new TestFileContent();
        file.setFilePath(path.toString());
        data.addTrait(file);
        expect(registry.register(hologram)).toBe(true);
        scheduler.runNext();
        expect(data.getText()).toEqual(List.of("Last good value"));

        Files.delete(path);
        scheduler.runNext();
        expect(data.getText()).toEqual(List.of("Last good value"));
        expect(scheduler.pendingTasks()).toEqual(1);
        Files.writeString(path, "Recovered");
        scheduler.runNext();
        expect(data.getText()).toEqual(List.of("Recovered"));
    }

    @FPTest(name = "Detaching page and file traits cancels updates and prevents later rescheduling")
    public void testTraitDetachStopsUpdates(Player player) throws IOException {
        Path path = Files.writeString(directory.resolve("lines.txt"), "File");
        FileContentTrait file = new TestFileContent();
        file.setFilePath(path.toString());
        MultiplePagesTrait pages = new TestPages();
        data.addTrait(pages).addTrait(file);
        expect(registry.register(hologram)).toBe(true);
        List<Runnable> pending = scheduler.pendingCommands();
        expect(pending).toHaveLength(2);
        data.getTraitTrait().removeTrait(pages);
        data.getTraitTrait().removeTrait(file);
        expect(scheduler.pendingTasks()).toEqual(0);

        // A task that was already running can finish after cancellation.
        data.setText(List.of("Detached"));
        for (Runnable update : pending) {
            update.run();
            expect(data.getText()).toEqual(List.of("Detached"));
        }

        pages.setCurrentPageIndex(1);
        file.updateHologram();
        scheduler.runPending();
        expect(scheduler.pendingTasks()).toEqual(0);
        expect(data.getText()).toEqual(List.of("Detached"));
    }

    @FPTest(name = "Dynamic trait attachment loads and registers once, then detaches during an update")
    public void testDynamicTrait(Player player) {
        expect(registry.register(hologram)).toBe(true);
        RecordingTrait trait = new RecordingTrait();
        trait.detachOnModify = true;
        data.addTrait(trait);
        expect(trait.calls).toEqual(List.of("attach", "load", "register"));
        data.getTraitTrait().onModify();
        expect(data.getTraitTrait().isTraitAttached(RecordingTrait.class)).toBe(false);
        registry.clear();
        expect(trait.calls).toEqual(List.of("attach", "load", "register", "unregister"));
    }

    @FPTest(name = "Failed dynamic registration releases resources and does not persist the trait")
    public void testRegistrationFailure(Player player) {
        expect(registry.register(hologram)).toBe(true);
        RecordingTrait trait = new RecordingTrait();
        trait.failRegistration = true;
        IllegalStateException failure = expect((Runnable) () -> data.addTrait(trait)).toThrow(IllegalStateException.class);
        expect(failure.getMessage()).toEqual("Registration failed");
        expect(trait.calls).toEqual(List.of("attach", "load", "register", "unregister"));
        expect(trait.getHologram()).toBeNull();
        expect(data.getTraitTrait().getTraits().contains(trait)).toBe(false);
        expect(JsonAdapter.hologramDataToJson(data).traits().contains(trait.getName())).toBe(false);
    }

    @FPTest(name = "Saving with a missing trait retains its name without activating it")
    public void testUnavailableTrait(Player player) {
        RecordingTrait trait = new RecordingTrait();
        data.addTrait(trait);
        HologramData restored = JsonAdapter.fromJson(JsonAdapter.toUnion(data));
        expect(restored.getTraitTrait().getTraits().isEmpty()).toBe(true);
        expect(JsonAdapter.hologramDataToJson(restored).traits().contains(trait.getName())).toBe(true);
    }

    @HologramTraitClass(traitName = "fh_test_recording_trait")
    private static class RecordingTrait extends HologramTrait {
        private final List<String> calls = new ArrayList<>();
        private boolean detachOnModify;
        private boolean failRegistration;

        @Override
        public void onAttach() {
            calls.add("attach");
        }

        @Override
        public void load() {
            calls.add("load");
        }

        @Override
        public void onRegister() {
            calls.add("register");
            if (failRegistration) {
                throw new IllegalStateException("Registration failed");
            }
        }

        @Override
        public void onModify() {
            if (detachOnModify) {
                hologram.getData().getTraitTrait().removeTrait(this);
            }
        }

        @Override
        public void onUnregister() {
            calls.add("unregister");
        }
    }

    @HologramTraitClass(traitName = "fh_test_failed_load")
    private static class BrokenLoadTrait extends RecordingTrait {
        @Override
        public void load() {
            super.load();
            throw new IllegalStateException("Expected trait load failure");
        }
    }

    @HologramTraitClass(traitName = "fh_test_animation")
    private class TestAnimation extends AnimationTrait {
        @Override
        public void onAttach() {
            super.onAttach();
            storage = new JDB(directory.resolve(getName()).toString());
        }
    }

    @HologramTraitClass(traitName = "fh_test_pages")
    private class TestPages extends MultiplePagesTrait {
        private TestPages() {
            super(HologramTraitTest.this.scheduler);
        }

        @Override
        public void onAttach() {
            super.onAttach();
            storage = new JDB(directory.resolve(getName()).toString());
        }
    }

    @HologramTraitClass(traitName = "fh_test_file_content")
    private class TestFileContent extends FileContentTrait {
        private TestFileContent() {
            super(HologramTraitTest.this.scheduler);
        }

        @Override
        public void onAttach() {
            super.onAttach();
            storage = new JDB(directory.resolve(getName()).toString());
        }
    }
}
