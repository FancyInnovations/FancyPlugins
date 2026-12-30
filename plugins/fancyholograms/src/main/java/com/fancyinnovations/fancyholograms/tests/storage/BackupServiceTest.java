package com.fancyinnovations.fancyholograms.tests.storage;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.backup.BackupService;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestRegistry;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.zip.ZipFile;

import static de.oliver.plugintests.Expectable.expect;

public class BackupServiceTest {

    private static final String NOTICE_TEMPLATE = """
            {
              "hologram_data": {"type": "TEXT"},
              "text_data": {"text": ["Welcome"]}
            }
            """;

    private final List<String> events = new ArrayList<>();
    private Path root;
    private Path data;
    private Path savedFile;
    private Path currentFile;
    private Path traitFile;
    private JsonStorage storage;
    private HologramRegistryImpl registry;
    private BackupService service;
    private boolean failRegistration;
    private boolean backupInstalled;

    @FPBeforeEach
    public void setUp(Player player) throws IOException {
        root = Files.createTempDirectory("fh-backup-test-");
        data = root.resolve("data");
        savedFile = data.resolve("holograms/saved.json");
        currentFile = data.resolve("holograms/current.json");
        traitFile = data.resolve("traits/file_content_trait/sign.json");
        storage = new JsonStorage(data.resolve("holograms").toFile());

        // Keep these test notifications out of other plugins' event listeners.
        registry = new TestRegistry(storage) {
            @Override
            protected void refreshHologram(Hologram hologram) {
                if (failRegistration && hologram.getData().getName().equals("saved")) {
                    backupInstalled = Files.exists(savedFile) && Files.notExists(currentFile);
                    throw new IllegalStateException("Simulated registration failure");
                }
            }

            @Override
            public void notifyLoaded() {
                events.add("load");
            }

            @Override
            public void notifyUnloaded(Collection<Hologram> previous) {
                events.add("unload");
            }
        };
        service = new BackupService(data.toFile(), root.resolve("backups").toFile(), storage, registry);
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

    @FPTest(name = "A backup contains hologram and trait files with their original contents")
    public void testCreateBackup(Player player) throws IOException {
        File backup = createBackup(player);
        try (ZipFile zip = new ZipFile(backup)) {
            expect(zip.size()).toEqual(2);
            checkEntry(zip, "holograms/saved.json");
            checkEntry(zip, "traits/file_content_trait/sign.json");
        }
    }

    @FPTest(name = "Missing and empty data folders produce no backup")
    public void testEmptyBackup(Player player) throws IOException {
        expect(service.createBackup()).toBe(BackupService.BackupResult.NO_DATA);
        Files.createDirectories(data.resolve("holograms"));
        expect(service.createBackup()).toBe(BackupService.BackupResult.NO_DATA);
        expect(service.listBackups().isEmpty()).toBe(true);
    }

    @FPTest(name = "Restoring a backup replaces both files and registered holograms")
    public void testRestoreBackup(Player player) throws IOException {
        File backup = createBackup(player);
        installCurrentData(player);

        expect(service.restoreBackup(backup)).toBe(true);
        expect(registry.getAll()).toHaveLength(1);
        expect(registry.mustGet("saved").getData(TextHologramData.class).getText()).toEqual(List.of("Welcome"));
        expect(storage.loadAllStrict()).toHaveLength(1);
        expect(Files.exists(savedFile)).toBe(true);
        expect(Files.notExists(currentFile)).toBe(true);
        expect(Files.readString(traitFile)).toEqual("{\"refreshInterval\":1000}");
        expect(events).toEqual(List.of("unload", "load"));
    }

    @FPTest(name = "A template backup can be restored even with hidden and disabled files")
    public void testTemplateBackup(Player player) throws IOException {
        Path template = data.resolve("templates/notice.json");
        Files.createDirectories(template.getParent());
        Files.writeString(template, NOTICE_TEMPLATE);
        Files.writeString(template.resolveSibling(".hidden.json"), "{");
        Files.writeString(template.resolveSibling("_disabled.json"), "{");
        File backup = createBackup();
        installCurrentData(player);

        expect(service.restoreBackup(backup)).toBe(true);
        expect(Files.readString(template)).toEqual(NOTICE_TEMPLATE);
        expect(Files.notExists(currentFile)).toBe(true);
        expect(registry.getAll().isEmpty()).toBe(true);
    }

    @FPTest(name = "A backup with only an invalid template cannot replace existing holograms")
    public void testInvalidTemplateBackup(Player player) throws IOException {
        Path template = data.resolve("templates/broken.json");
        Files.createDirectories(template.getParent());
        Files.writeString(template, "{\"hologram_data\": {\"type\": \"TEXT\"}}");
        File backup = createBackup();
        Hologram current = installCurrentData(player);
        String original = Files.readString(currentFile);

        expect(service.restoreBackup(backup)).toBe(false);
        expect(Files.notExists(template)).toBe(true);
        checkCurrentData(current, original);
    }

    @FPTest(name = "A valid hologram cannot hide a broken template during backup restore")
    public void testInvalidTemplateWithHolograms(Player player) throws IOException {
        Path template = data.resolve("templates/notice.json");
        Files.createDirectories(template.getParent());
        Files.writeString(template, "{\"hologram_data\": {\"type\": \"TEXT\"}}");
        File backup = createBackup(player);

        Hologram current = installCurrentData(player);
        String original = Files.readString(currentFile);
        Files.createDirectories(template.getParent());
        Files.writeString(template, NOTICE_TEMPLATE);

        expect(service.restoreBackup(backup)).toBe(false);
        expect(Files.readString(template)).toEqual(NOTICE_TEMPLATE);
        checkCurrentData(current, original);
    }

    @FPTest(name = "A template-only backup is rejected if any template is invalid")
    public void testMixedTemplateBackup(Player player) throws IOException {
        Path templates = Files.createDirectories(data.resolve("templates"));
        Files.writeString(templates.resolve("notice.json"), NOTICE_TEMPLATE);
        Files.writeString(templates.resolve("broken.json"), "{");
        File backup = createBackup();
        Hologram current = installCurrentData(player);
        String original = Files.readString(currentFile);

        expect(service.restoreBackup(backup)).toBe(false);
        expect(Files.notExists(templates)).toBe(true);
        checkCurrentData(current, original);
    }

    @FPTest(name = "A backup containing invalid hologram data leaves existing files and registry untouched")
    public void testCorruptBackup(Player player) throws IOException {
        Files.createDirectories(data.resolve("holograms"));
        Files.writeString(data.resolve("holograms/broken.json"), "[{}]");
        File backup = createBackup();
        Hologram current = installCurrentData(player);
        String original = Files.readString(currentFile);

        expect(service.restoreBackup(backup)).toBe(false);
        expect(Files.notExists(data.resolve("holograms/broken.json"))).toBe(true);
        checkCurrentData(current, original);

        Files.writeString(backup.toPath(), "invalid ZIP");
        expect(service.restoreBackup(backup)).toBe(false);
        checkCurrentData(current, original);
    }

    @FPTest(name = "A registration failure after the file swap restores the previous holograms and files")
    public void testBackupRestoreRollback(Player player) throws IOException {
        File backup = createBackup(player);
        Hologram current = installCurrentData(player);
        String original = Files.readString(currentFile);
        failRegistration = true;

        expect(service.restoreBackup(backup)).toBe(false);
        expect(backupInstalled).toBe(true);
        expect(Files.notExists(savedFile)).toBe(true);
        checkCurrentData(current, original);
    }

    private File createBackup(Player player) throws IOException {
        TextHologramData saved = new TextHologramData("saved", player.getLocation()).setText(List.of("Welcome"));
        storage.saveBatchStrict(List.of(saved));
        Files.createDirectories(traitFile.getParent());
        Files.writeString(traitFile, "{\"refreshInterval\":1000}");
        return createBackup();
    }

    private File createBackup() {
        expect(service.createBackup()).toBe(BackupService.BackupResult.CREATED);
        List<File> backups = service.listBackups();
        expect(backups).toHaveLength(1);
        return backups.getFirst();
    }

    private void checkEntry(ZipFile zip, String path) throws IOException {
        expect(zip.getEntry(path)).toBeDefined();
        try (InputStream input = zip.getInputStream(zip.getEntry(path))) {
            expect(Arrays.equals(input.readAllBytes(), Files.readAllBytes(data.resolve(path)))).toBe(true);
        }
    }

    private Hologram installCurrentData(Player player) throws IOException {
        FileUtils.deleteDirectory(data);
        TextHologramData current = new TextHologramData("current", player.getLocation());
        storage.saveBatchStrict(List.of(current));
        Files.createDirectories(traitFile.getParent());
        Files.writeString(traitFile, "{\"refreshInterval\":500}");
        Hologram hologram = new HologramMock(current);
        expect(registry.register(hologram)).toBe(true);
        return hologram;
    }

    private void checkCurrentData(Hologram current, String original) throws IOException {
        expect(registry.getAll()).toHaveLength(1);
        expect(registry.mustGet("current")).toBe(current);
        expect(Files.readString(currentFile)).toEqual(original);
        expect(Files.readString(traitFile)).toEqual("{\"refreshInterval\":500}");
        expect(events.isEmpty()).toBe(true);
    }
}
