package com.fancyinnovations.fancyholograms.tests.commands;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.backup.BackupService;
import com.fancyinnovations.fancyholograms.commands.fancyholograms.BackupCMD;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import com.fancyinnovations.fancyholograms.tests.mocks.TestRegistry;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import de.oliver.fancylib.translations.message.Message;
import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static de.oliver.plugintests.Expectable.expect;

public class BackupCommandTest {

    private TestPlayer viewer;
    private BukkitCommandActor actor;
    private Path root;
    private Path backups;
    private JsonStorage storage;
    private HologramRegistryImpl registry;
    private BackupService service;
    private BackupCMD command;

    @FPBeforeEach
    public void setUp(Player player) throws IOException {
        viewer = new TestPlayer(player);
        actor = viewer.actor();
        root = Files.createTempDirectory("fh-backup-command-");
        Path data = root.resolve("data");
        backups = root.resolve("backups");
        storage = new JsonStorage(data.resolve("holograms").toFile());

        registry = new TestRegistry(storage);
        service = new BackupService(data.toFile(), backups.toFile(), storage, registry);
        command = new BackupCMD(service);
    }

    @FPAfterEach
    public void tearDown(Player player) throws IOException {
        try {
            if (registry != null) {
                registry.clear();
            }
        } finally {
            if (root != null) {
                FileUtils.deleteDirectory(root);
            }
        }
    }

    @FPTest(name = "Backup create reports empty data and creates a ZIP once data exists")
    public void testCreateBackup(Player player) throws IOException {
        command.create(actor);
        expect(viewer.messages().getLast()).toEqual(message("create.no_data").buildComponent());
        expect(service.listBackups().isEmpty()).toBe(true);

        saveText("Welcome");
        command.create(actor);
        expect(viewer.messages().getLast()).toEqual(message("create.success").buildComponent());
        List<File> files = service.listBackups();
        expect(files).toHaveLength(1);
        expect(files.getFirst().length() > 0).toBe(true);
    }

    @FPTest(name = "Backup list only shows ZIP files and includes the correct count")
    public void testListBackups(Player player) throws IOException {
        Files.writeString(backups, "Not a directory");
        command.list(actor);
        expect(viewer.messages().getLast()).toEqual(message("list.empty").buildComponent());
        Files.delete(backups);

        Files.createDirectories(backups.resolve("folder.zip"));
        Files.writeString(backups.resolve("notes.txt"), "Keep");
        viewer.messages().clear();
        command.list(actor);
        expect(viewer.messages().getLast()).toEqual(message("list.empty").buildComponent());

        File backup = createBackup();
        Files.copy(backup.toPath(), backups.resolve("copy.zip"));
        viewer.messages().clear();
        command.list(actor);
        expect(viewer.messages()).toHaveLength(3);
        expect(viewer.messages().getFirst()).toEqual(message("list.header").replace("count", "2").buildComponent());
        for (String file : List.of(backup.getName(), "copy.zip")) {
            Component entry = message("list.entry").replace("file", file).buildComponent();
            expect(viewer.messages().contains(entry)).toBe(true);
        }
    }

    @FPTest(name = "Backup delete removes only the chosen backup and reports missing files")
    public void testDeleteBackup(Player player) throws IOException {
        File backup = createBackup();
        Path notes = Files.writeString(backups.resolve("notes.txt"), "Keep");
        Files.copy(backup.toPath(), backups.resolve("copy.zip"));

        command.delete(actor, "notes.txt");
        checkFileMessage("delete.not_found", "notes.txt");
        expect(Files.readString(notes)).toEqual("Keep");

        command.delete(actor, "copy.zip");
        checkFileMessage("delete.success", "copy.zip");
        expect(service.listBackups()).toEqual(List.of(backup));

        command.delete(actor, "copy.zip");
        checkFileMessage("delete.not_found", "copy.zip");
    }

    @FPTest(name = "Backup restore reports a missing file and restores the selected archive")
    public void testRestoreBackup(Player player) throws IOException {
        File backup = createBackup();
        TextHologramData current = saveText("Changed");
        Hologram hologram = new HologramMock(current);
        expect(registry.register(hologram)).toBe(true);

        command.restore(actor, "missing.zip");
        checkFileMessage("restore.not_found", "missing.zip");
        expect(registry.mustGet("sign")).toBe(hologram);

        command.restore(actor, backup.getName());
        checkFileMessage("restore.success", backup.getName());
        expect(registry.mustGet("sign").getData(TextHologramData.class).getText()).toEqual(List.of("Welcome"));
        TextHologramData restored = (TextHologramData) storage.loadAllStrict().iterator().next();
        expect(restored.getText()).toEqual(List.of("Welcome"));
    }

    private TextHologramData saveText(String text) throws IOException {
        TextHologramData data = new TextHologramData("sign", viewer.player().getLocation()).setText(List.of(text));
        storage.saveBatchStrict(List.of(data));
        return data;
    }

    private File createBackup() throws IOException {
        saveText("Welcome");
        expect(service.createBackup()).toBe(BackupService.BackupResult.CREATED);
        return service.listBackups().getFirst();
    }

    private Message message(String key) {
        return FancyHologramsPlugin.get().getTranslator()
                .translate("commands.fancyholograms.backup." + key)
                .withPrefix();
    }

    private void checkFileMessage(String key, String file) {
        expect(viewer.messages().getLast()).toEqual(message(key).replace("file", file).buildComponent());
    }
}
