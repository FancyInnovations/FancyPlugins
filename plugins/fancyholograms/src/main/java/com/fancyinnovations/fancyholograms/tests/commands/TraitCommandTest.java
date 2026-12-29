package com.fancyinnovations.fancyholograms.tests.commands;

import com.fancyinnovations.fancyholograms.animation.AnimationAxis;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.trait.HologramTrait;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitRegistry.TraitInfo;
import com.fancyinnovations.fancyholograms.commands.hologram.edit.TraitCMD;
import com.fancyinnovations.fancyholograms.commands.traits.AnimationTraitCMD;
import com.fancyinnovations.fancyholograms.commands.traits.FileContentTraitCMD;
import com.fancyinnovations.fancyholograms.commands.traits.MultiplePagesTraitCMD;
import com.fancyinnovations.fancyholograms.commands.types.DurationCommandType;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import com.fancyinnovations.fancyholograms.tests.mocks.TestScheduler;
import com.fancyinnovations.fancyholograms.trait.builtin.AnimationTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.FileContentTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.MultiplePagesTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.MultiplePagesTrait.Mode;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import de.oliver.fancylib.duration.FancyDuration;
import de.oliver.fancylib.translations.Translator;
import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentIteratorType;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.exception.CommandErrorException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static de.oliver.plugintests.Expectable.expect;

public class TraitCommandTest {

    private final TestScheduler scheduler = new TestScheduler();
    private TestPlayer viewer;
    private BukkitCommandActor actor;
    private Translator translator;
    private TextHologramData data;
    private Hologram hologram;
    private Path directory;

    @FPBeforeEach
    public void setUp(Player player) {
        viewer = new TestPlayer(player);
        actor = viewer.actor();
        translator = FancyHologramsPlugin.get().getTranslator();
        data = new TextHologramData(UUID.randomUUID().toString(), player.getLocation());
        data.setPersistent(false);
        hologram = new HologramMock(data);
    }

    @FPAfterEach
    public void tearDown(Player player) throws IOException {
        try {
            if (data != null) {
                data.getTraitTrait().onUnregister();
            }
        } finally {
            scheduler.shutdownNow();
            if (directory != null) {
                FileUtils.deleteDirectory(directory);
            }
        }
    }

    @FPTest(name = "Attaching a trait twice keeps the original instance")
    public void testTraitAttach(Player player) {
        TraitInfo info = FancyHologramsPlugin.get().getTraitRegistry().getTrait("file_content_trait");
        int before = data.getTraitTrait().getTraits().size();
        TraitCMD.INSTANCE.attach(actor, hologram, info);
        FileContentTrait attached = data.getTraitTrait().getTrait(FileContentTrait.class);
        expect(attached).toBeDefined();
        expect(attached.getHologram()).toBe(hologram);
        expect(viewer.messages().getLast()).toEqual(traitMessage("attach.success", info));

        TraitCMD.INSTANCE.attach(actor, hologram, info);
        expect(data.getTraitTrait().getTraits().size()).toEqual(before + 1);
        expect(data.getTraitTrait().getTrait(FileContentTrait.class)).toBe(attached);
        expect(viewer.messages().getLast()).toEqual(traitMessage("attach.already_attached", info));
    }

    @FPTest(name = "Detaching a cycling trait stops its task and reports repeated removal")
    public void testTraitDetach(Player player) {
        MultiplePagesTrait pages = attachPages();
        pages.setMode(Mode.CYCLE);
        expect(scheduler.pendingTasks()).toEqual(1);
        TraitInfo info = FancyHologramsPlugin.get().getTraitRegistry().getTrait(pages.getName());

        TraitCMD.INSTANCE.detach(actor, hologram, info);
        expect(data.getTraitTrait().isTraitAttached(MultiplePagesTrait.class)).toBe(false);
        expect(scheduler.pendingTasks()).toEqual(0);
        expect(viewer.messages().getLast()).toEqual(traitMessage("detach.success", info));

        TraitCMD.INSTANCE.detach(actor, hologram, info);
        expect(viewer.messages().getLast()).toEqual(traitMessage("detach.not_attached", info));
    }

    private Component traitMessage(String key, TraitInfo info) {
        return translator.translate("commands.hologram.edit.trait." + key)
                .withPrefix()
                .replace("hologram", data.getName())
                .replace("name", info.name())
                .buildComponent();
    }

    @FPTest(name = "Listing traits suggests detaching each trait from the selected hologram")
    public void testTraitList(Player player) {
        TraitCMD.INSTANCE.list(actor, hologram);
        Component empty = translator.translate("commands.hologram.edit.trait.list.no_traits")
                .withPrefix().replace("hologram", data.getName()).buildComponent();
        expect(viewer.messages()).toEqual(List.of(empty));

        viewer.messages().clear();
        data.addTrait(new MultiplePagesTrait(scheduler));
        data.addTrait(new FileContentTrait(scheduler));
        TraitCMD.INSTANCE.list(actor, hologram);
        expect(viewer.messages().size()).toEqual(3);
        expectTraitEntry(viewer.messages().get(1), "multiple_pages_trait");
        expectTraitEntry(viewer.messages().get(2), "file_content_trait");
    }

    private void expectTraitEntry(Component entry, String name) {
        Component expected = translator.translate("commands.hologram.edit.trait.list.entry")
                .replace("hologram", data.getName()).replace("name", name).buildComponent();
        expect(entry).toEqual(expected);
        if (!translator.getSelectedLanguage().getLanguageCode().equals("default")) {
            return;
        }

        String command = "/hologram edit " + data.getName() + " trait detach " + name;
        for (Component part : entry.iterable(ComponentIteratorType.DEPTH_FIRST)) {
            if (ClickEvent.suggestCommand(command).equals(part.clickEvent())) {
                return;
            }
        }
        throw new AssertionError("Missing suggestion for " + command);
    }

    @FPTest(name = "Animation info shows the current preset, status and only the supported settings")
    public void testAnimationInfo(Player player) {
        TraitInfo info = FancyHologramsPlugin.get().getTraitRegistry().getTrait("animation_trait");
        data.addTrait(info.clazz());
        expect(data.getTraitTrait().getTrait(AnimationTrait.class)).toBeDefined();
        AnimationTraitCMD.INSTANCE.info(actor, hologram);

        String key = "commands.hologramtrait.animation.info.";
        expect(viewer.messages()).toEqual(List.of(
                translator.translate(key + "header").withPrefix().replace("hologram", data.getName()).buildComponent(),
                translator.translate(key + "preset").replace("preset", "float").buildComponent(),
                translator.translate(key + "status_playing").buildComponent(),
                translator.translate(key + "setting").replace("setting", "duration").replace("value", "3s").buildComponent(),
                translator.translate(key + "setting").replace("setting", "height").replace("value", "0.25").buildComponent()
        ));
    }

    @FPTest(name = "The float preset rejects unsupported settings and invalid durations and heights")
    public void testAnimationValidation(Player player) {
        AnimationTrait trait = new AnimationTrait();
        data.addTrait(trait);
        AnimationTrait.Configuration original = trait.getConfig();
        AnimationTraitCMD command = AnimationTraitCMD.INSTANCE;
        command.axis(actor, hologram, AnimationAxis.Z);
        command.duration(actor, hologram, FancyDuration.parse("499ms"));
        command.height(actor, hologram, 0);
        command.resume(actor, hologram);

        String key = "commands.hologramtrait.animation.";
        expect(trait.getConfig()).toBe(original);
        expect(viewer.messages()).toEqual(List.of(
                translator.translate(key + "setting_not_supported").withPrefix()
                        .replace("setting", "axis").replace("preset", "float").replace("settings", "duration, height").buildComponent(),
                translator.translate(key + "invalid_duration").withPrefix()
                        .replace("duration", "499ms").replace("min", "500ms").replace("max", "1h").buildComponent(),
                translator.translate(key + "invalid_number").withPrefix()
                        .replace("value", "0.0").replace("min", "0.01").replace("max", "64.0").buildComponent(),
                translator.translate(key + "resume.not_paused").withPrefix().replace("hologram", data.getName()).buildComponent()
        ));
    }

    @FPTest(name = "Page info reports the mode, formatted delay and one-based page number")
    public void testMultiplePagesInfo(Player player) {
        MultiplePagesTrait pages = attachPages();
        pages.setCurrentPageIndex(1);
        pages.setCycleDelay(1500);
        scheduler.runPending();
        MultiplePagesTraitCMD.INSTANCE.info(actor, hologram);

        String key = "commands.hologramtrait.multiple_pages.info.";
        String preview = "<hover:show_text:'First\nSecond'>[1]</hover> <hover:show_text:'Third\nFourth'>[2]</hover> ";
        expect(viewer.messages()).toEqual(List.of(
                translator.translate(key + "header").withPrefix().replace("hologram", data.getName()).buildComponent(),
                translator.translate(key + "mode").replace("mode", "MANUAL").buildComponent(),
                translator.translate(key + "delay").replace("delay", "1s500ms").buildComponent(),
                translator.translate(key + "current_index").replace("index", "2").buildComponent(),
                translator.translate(key + "pages").replace("pages", preview).buildComponent()
        ));
    }

    @FPTest(name = "Switching from cycling to manual mode keeps the current page visible")
    public void testMultiplePagesMode(Player player) {
        MultiplePagesTrait pages = attachPages();
        MultiplePagesTraitCMD.INSTANCE.mode(actor, hologram, Mode.CYCLE);
        scheduler.runNext();
        expect(data.getText()).toEqual(List.of("First", "Second"));
        scheduler.runNext();
        expect(data.getText()).toEqual(List.of("Third", "Fourth"));

        MultiplePagesTraitCMD.INSTANCE.mode(actor, hologram, Mode.MANUAL);
        scheduler.runPending();
        expect(pages.getMode()).toBe(Mode.MANUAL);
        expect(data.getText()).toEqual(List.of("Third", "Fourth"));
        expect(scheduler.pendingTasks()).toEqual(0);

        MultiplePagesTraitCMD.INSTANCE.mode(actor, hologram, Mode.RANDOM);
        expect(pages.getMode()).toBe(Mode.RANDOM);
        expect(scheduler.pendingTasks()).toEqual(1);
    }

    @FPTest(name = "Page delay reschedules the cycle and rejects zero and off")
    public void testMultiplePagesDelay(Player player) {
        MultiplePagesTrait pages = attachPages();
        pages.setMode(Mode.CYCLE);
        MultiplePagesTraitCMD.INSTANCE.delay(actor, hologram, FancyDuration.parse("1s250ms"));
        expect(pages.getCycleDelay()).toEqual(1250L);
        for (String invalid : List.of("0ms", "off")) {
            Runnable command = () -> MultiplePagesTraitCMD.INSTANCE.delay(actor, hologram, FancyDuration.parse(invalid));
            expect(command).toThrow(DurationCommandType.InvalidTimeException.class);
        }
        expect(pages.getCycleDelay()).toEqual(1250L);
        expect(scheduler.pendingTasks()).toEqual(1);
        expect(scheduler.interval(TimeUnit.MILLISECONDS)).toEqual(1250L);
    }

    @FPTest(name = "Page selection accepts one-based indexes and ignores out-of-range values")
    public void testMultiplePagesCurrentIndex(Player player) {
        MultiplePagesTrait pages = attachPages();
        MultiplePagesTraitCMD.INSTANCE.currentIndex(actor, hologram, 2);
        scheduler.runPending();
        expect(pages.getCurrentPageIndex()).toEqual(1);
        expect(data.getText()).toEqual(List.of("Third", "Fourth"));

        MultiplePagesTraitCMD.INSTANCE.currentIndex(actor, hologram, 0);
        MultiplePagesTraitCMD.INSTANCE.currentIndex(actor, hologram, 3);
        expect(pages.getCurrentPageIndex()).toEqual(1);
        expect(scheduler.pendingTasks()).toEqual(0);
        MultiplePagesTraitCMD.INSTANCE.currentIndex(actor, hologram, 1);
        scheduler.runPending();
        expect(data.getText()).toEqual(List.of("First", "Second"));
    }

    @FPTest(name = "Adding a line changes only the requested page")
    public void testMultiplePagesAddLine(Player player) {
        MultiplePagesTrait pages = attachPages();
        MultiplePagesTraitCMD.INSTANCE.addLine(actor, hologram, 2, "Fifth");
        scheduler.runPending();
        expect(pages.getPages().get(1).lines()).toEqual(List.of("Third", "Fourth", "Fifth"));
        expect(data.getText()).toEqual(List.of("First", "Second"));

        MultiplePagesTraitCMD.INSTANCE.addLine(actor, hologram, 0, "Invalid");
        MultiplePagesTraitCMD.INSTANCE.addLine(actor, hologram, 3, "Invalid");
        expect(scheduler.pendingTasks()).toEqual(0);
        expect(pages.getPages().size()).toEqual(2);
    }

    @FPTest(name = "Removing a line uses one-based indexes and preserves its neighbors")
    public void testMultiplePagesRemoveLine(Player player) {
        MultiplePagesTrait pages = attachPages();
        MultiplePagesTraitCMD.INSTANCE.removeLine(actor, hologram, 1, 0);
        MultiplePagesTraitCMD.INSTANCE.removeLine(actor, hologram, 1, 3);
        MultiplePagesTraitCMD.INSTANCE.removeLine(actor, hologram, 3, 1);
        expect(scheduler.pendingTasks()).toEqual(0);

        MultiplePagesTraitCMD.INSTANCE.removeLine(actor, hologram, 1, 1);
        scheduler.runPending();
        expect(data.getText()).toEqual(List.of("Second"));
        expect(pages.getPages().get(1).lines()).toEqual(List.of("Third", "Fourth"));
    }

    @FPTest(name = "Setting the last line updates the visible page and rejects invalid positions")
    public void testMultiplePagesSetLine(Player player) {
        MultiplePagesTrait pages = attachPages();
        MultiplePagesTraitCMD.INSTANCE.setLine(actor, hologram, 1, 2, "Edited");
        scheduler.runPending();
        expect(data.getText()).toEqual(List.of("First", "Edited"));

        MultiplePagesTraitCMD.INSTANCE.setLine(actor, hologram, 0, 1, "Invalid");
        MultiplePagesTraitCMD.INSTANCE.setLine(actor, hologram, 1, 0, "Invalid");
        MultiplePagesTraitCMD.INSTANCE.setLine(actor, hologram, 1, 3, "Invalid");
        expect(scheduler.pendingTasks()).toEqual(0);
        expect(pages.getPages().getFirst().lines()).toEqual(List.of("First", "Edited"));
    }

    private MultiplePagesTrait attachPages() {
        MultiplePagesTrait pages = new MultiplePagesTrait(scheduler);
        pages.setMode(Mode.MANUAL);
        pages.setLines(0, List.of("First", "Second"));
        pages.setLines(1, List.of("Third", "Fourth"));
        register(pages);
        scheduler.runPending();
        return pages;
    }

    @FPTest(name = "File info shows the configured path and disabled interval")
    public void testFileContentInfo(Player player) throws IOException {
        FileContentTrait file = attachFile();
        Path path = sourceFile("Content");
        file.setFilePath(path.toString());
        FileContentTraitCMD.INSTANCE.info(actor, hologram);

        String key = "commands.hologramtrait.file_content.info.";
        expect(viewer.messages()).toEqual(List.of(
                translator.translate(key + "header").withPrefix().replace("hologram", data.getName()).buildComponent(),
                translator.translate(key + "file_path").withPrefix()
                        .replace("hologram", data.getName()).replace("file_path", path.toString()).buildComponent(),
                translator.translate(key + "refresh_interval").withPrefix()
                        .replace("hologram", data.getName()).replace("refresh_interval", "off").buildComponent()
        ));
    }

    @FPTest(name = "Changing the file path reads a text file and rejects invalid paths without replacing it")
    public void testFileContentSetFilePath(Player player) throws IOException {
        FileContentTrait file = attachFile();
        Path path = sourceFile("First\nSecond");
        FileContentTraitCMD.INSTANCE.setFilePath(actor, hologram, path.toString());
        scheduler.runPending();
        expect(data.getText()).toEqual(List.of("First", "Second"));

        for (String invalid : List.of(directory.toString(), directory.resolve("missing.txt").toString(), "bad\0path")) {
            Runnable command = () -> FileContentTraitCMD.INSTANCE.setFilePath(actor, hologram, invalid);
            expect(command).toThrow(CommandErrorException.class);
        }
        expect(file.getConfig().filePath()).toEqual(path.toString());
        expect(scheduler.pendingTasks()).toEqual(0);
    }

    @FPTest(name = "File refresh accepts a duration, zero and off, and rejects invalid negative intervals")
    public void testFileContentSetRefreshInterval(Player player) throws IOException {
        FileContentTrait file = attachFile();
        file.setFilePath(sourceFile("Text").toString());
        FileContentTraitCMD.INSTANCE.setRefreshInterval(actor, hologram, FancyDuration.parse("500ms"));
        expect(scheduler.pendingTasks()).toEqual(1);
        expect(scheduler.interval(TimeUnit.MILLISECONDS)).toEqual(500L);

        for (long millis : List.of(0L, -1L)) {
            FileContentTraitCMD.INSTANCE.setRefreshInterval(actor, hologram, new FancyDuration(millis));
            scheduler.runPending();
            expect(file.getConfig().refreshInterval()).toEqual(millis);
            expect(scheduler.pendingTasks()).toEqual(0);
        }

        Runnable invalid = () -> FileContentTraitCMD.INSTANCE.setRefreshInterval(actor, hologram, new FancyDuration(-2));
        expect(invalid).toThrow(DurationCommandType.InvalidTimeException.class);
        expect(file.getConfig().refreshInterval()).toEqual(-1L);
    }

    @FPTest(name = "Manual file updates read new lines and reject a missing file without clearing text")
    public void testFileContentUpdate(Player player) throws IOException {
        FileContentTrait file = attachFile();
        Path path = sourceFile("Before");
        file.setFilePath(path.toString());
        scheduler.runPending();
        expect(data.getText()).toEqual(List.of("Before"));

        Files.writeString(path, "After\nUpdate");
        FileContentTraitCMD.INSTANCE.update(actor, hologram);
        scheduler.runPending();
        expect(data.getText()).toEqual(List.of("After", "Update"));
        expect(scheduler.pendingTasks()).toEqual(0);

        Files.delete(path);
        Runnable missing = () -> FileContentTraitCMD.INSTANCE.update(actor, hologram);
        expect(missing).toThrow(CommandErrorException.class);
        expect(scheduler.pendingTasks()).toEqual(0);
        expect(data.getText()).toEqual(List.of("After", "Update"));
    }

    private FileContentTrait attachFile() {
        FileContentTrait file = new FileContentTrait(scheduler);
        file.setRefreshInterval(-1);
        register(file);
        return file;
    }

    private void register(HologramTrait trait) {
        data.addTrait(trait);
        data.getTraitTrait().load();
        data.getTraitTrait().onRegister();
    }

    private Path sourceFile(String content) throws IOException {
        directory = Files.createTempDirectory("fh-trait-command-");
        return Files.writeString(directory.resolve("lines.txt"), content);
    }
}
