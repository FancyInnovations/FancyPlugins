package com.fancyinnovations.fancyholograms.backup;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import com.fancyinnovations.fancyholograms.storage.HologramStorage;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.template.HologramTemplateService;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import com.google.gson.JsonParser;
import de.oliver.fancyanalytics.logger.properties.StringProperty;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.*;

public class BackupService {

    public static final File BACKUP_FOLDER = new File("plugins/FancyHolograms/backups");
    private static final File DATA_FOLDER = new File("plugins/FancyHolograms/data");

    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");

    private final File dataFolder;
    private final File backupFolder;
    private final HologramStorage storage;
    private final HologramRegistryImpl registry;

    public BackupService() {
        this(DATA_FOLDER, BACKUP_FOLDER, FancyHologramsPlugin.get().getStorage(), FancyHologramsPlugin.get().getRegistry());

        // Schedule the backup task to run every hour
        FancyHologramsPlugin.get().getHologramThread().scheduleWithFixedDelay(
                this::runBackupTask,
                20L,
                60, TimeUnit.MINUTES
        );
    }

    public BackupService(File dataFolder, File backupFolder, HologramStorage storage, HologramRegistryImpl registry) {
        this.dataFolder = dataFolder;
        this.backupFolder = backupFolder;
        this.storage = storage;
        this.registry = registry;
    }

    private static void zip(Path sourceDir, Path zipPath) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zipPath));
             Stream<Path> paths = Files.walk(sourceDir)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                ZipEntry zipEntry = new ZipEntry(sourceDir.relativize(path).toString().replace(File.separatorChar, '/'));
                zos.putNextEntry(zipEntry);
                Files.copy(path, zos);
                zos.closeEntry();
            }
        }
    }

    private static boolean unzip(Path zipPath, Path targetDir) throws IOException {
        boolean hasData = false;
        try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry zipEntry = entries.nextElement();
                Path newPath = targetDir.resolve(zipEntry.getName()).normalize();
                if (!newPath.startsWith(targetDir) || zipEntry.getName().contains("\\")) {
                    throw new IOException("Invalid backup entry: " + zipEntry.getName());
                }
                if (zipEntry.isDirectory()) {
                    Files.createDirectories(newPath);
                } else {
                    Files.createDirectories(newPath.getParent());
                    CRC32 checksum = new CRC32();
                    try (CheckedInputStream input = new CheckedInputStream(zip.getInputStream(zipEntry), checksum)) {
                        Files.copy(input, newPath);
                    }
                    if (checksum.getValue() != zipEntry.getCrc() || Files.size(newPath) != zipEntry.getSize()) {
                        throw new IOException("Corrupt backup entry: " + zipEntry.getName());
                    }
                    Path relative = targetDir.relativize(newPath);
                    if (relative.getNameCount() > 1 && relative.getName(0).toString().equals("templates")) {
                        continue; // templates are validated after the archive has been extracted
                    }
                    if (newPath.getFileName().toString().endsWith(".json")) {
                        try (BufferedReader reader = Files.newBufferedReader(newPath)) {
                            JsonParser.parseReader(reader);
                        }
                        if (relative.getNameCount() > 1 && (relative.getName(0).toString().equals("holograms") || relative.getName(0).toString().equals("traits"))) {
                            hasData = true;
                        }
                    }
                }
            }
        }
        return hasData;
    }

    /**
     * Creates a backup of the data folder by zipping its contents into a timestamped zip file in the backup folder.
     * If the backup folder does not exist, it will be created.
     *
     * @return the result of the backup operation
     */
    public BackupResult createBackup() {
        synchronized (storage) {
            return createBackupLocked();
        }
    }

    private BackupResult createBackupLocked() {
        if (!dataFolder.isDirectory()) {
            return BackupResult.NO_DATA;
        }

        try (Stream<Path> paths = Files.walk(dataFolder.toPath())) {
            if (paths.noneMatch(Files::isRegularFile)) {
                return BackupResult.NO_DATA;
            }
        } catch (IOException | UncheckedIOException e) {
            FancyHologramsPlugin.get().getFancyLogger().error(
                    "Failed to inspect data folder before creating backup",
                    StringProperty.of("file", dataFolder.toString()),
                    ThrowableProperty.of(e)
            );
            return BackupResult.FAILED;
        }

        if (!backupFolder.exists()) {
            backupFolder.mkdirs();
        }

        String date = DATE_FORMAT.format(new Date(System.currentTimeMillis()));

        File backupFile = new File(backupFolder, "FH_" + date + ".zip");
        Path temporary = null;
        try {
            temporary = Files.createTempFile(backupFolder.toPath(), ".FH_", ".zip.tmp");
            zip(dataFolder.toPath(), temporary);
            Files.move(temporary, backupFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | UncheckedIOException e) {
            FancyHologramsPlugin.get().getFancyLogger().error(
                    "Failed to create backup",
                    StringProperty.of("file", backupFile.toString()),
                    ThrowableProperty.of(e)
            );
            return BackupResult.FAILED;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException e) {
                    FancyHologramsPlugin.get().getFancyLogger().warn("Failed to remove temporary backup", ThrowableProperty.of(e));
                }
            }
        }

        return BackupResult.CREATED;
    }

    /**
     * Lists all backup files in the backup folder.
     *
     * @return a list of backup files
     */
    public List<File> listBackups() {
        if (!backupFolder.exists()) {
            backupFolder.mkdirs();
        }
        File[] files = backupFolder.listFiles(file -> file.isFile() && file.getName().endsWith(".zip"));
        return files == null ? List.of() : List.of(files);
    }

    /**
     * Restores a backup by unzipping the specified backup file into the data folder.
     *
     * @param backupFile the backup file to restore
     * @return true if the backup was restored successfully, false otherwise
     */
    public boolean restoreBackup(File backupFile) {
        if (!backupFile.isFile() || !backupFile.getName().endsWith(".zip")) {
            return false;
        }

        try {
            synchronized (storage) {
                restoreBackupLocked(backupFile);
            }
            return true;
        } catch (IOException | RuntimeException | LinkageError e) {
            FancyHologramsPlugin.get().getFancyLogger().error(
                    "Failed to restore backup",
                    StringProperty.of("file", backupFile.toString()),
                    ThrowableProperty.of(e)
            );
            return false;
        }
    }

    private void restoreBackupLocked(File backupFile) throws IOException {
        Path dataPath = dataFolder.toPath().toAbsolutePath();
        Files.createDirectories(dataPath.getParent());

        Path temporary = Files.createTempDirectory(dataPath.getParent(), ".fh-restore-");
        Path staged = temporary.resolve("data");
        Path previous = temporary.resolve("previous");
        boolean restored = false;

        try {
            Files.createDirectory(staged);
            boolean hasData = unzip(backupFile.toPath(), staged);

            File templatesFolder = staged.resolve("templates").toFile();
            if (templatesFolder.isDirectory()) {
                HologramTemplateService templateService = new HologramTemplateService(templatesFolder);
                List<String> failedTemplates = templateService.load();
                if (!failedTemplates.isEmpty()) {
                    throw new IOException("Invalid templates in backup: " + String.join(", ", failedTemplates));
                }
                hasData |= !templateService.getAll().isEmpty();
            }

            if (!hasData) {
                throw new IOException("Backup contains no hologram, trait or valid template data");
            }

            JsonStorage stagedStorage = new JsonStorage(staged.resolve("holograms").toFile());
            Collection<HologramData> holograms = stagedStorage.loadAllStrict();
            applyBackup(dataPath, staged, previous, holograms);
            restored = true;
        } finally {
            // Keep the original data for manual recovery if rollback failed.
            if (restored || Files.notExists(previous)) {
                try {
                    FileUtils.deleteDirectory(temporary);
                } catch (IOException e) {
                    FancyHologramsPlugin.get().getFancyLogger().warn(
                            "Failed to remove restore staging directory " + temporary,
                            ThrowableProperty.of(e)
                    );
                }
            }
        }
    }

    private void reloadTemplates() {
        if (DATA_FOLDER.equals(dataFolder)) {
            FancyHologramsPlugin.get().getTemplateService().load();
        }
    }

    private void applyBackup(
            Path dataPath,
            Path staged,
            Path previous,
            Collection<HologramData> holograms
    ) throws IOException {
        List<Hologram> previousHolograms = List.copyOf(registry.getAll());

        try {
            registry.unloadAll();
            if (Files.exists(dataPath)) {
                Files.move(dataPath, previous);
            }
            Files.move(staged, dataPath);

            registry.registerAll(holograms);
            reloadTemplates();
            registry.notifyUnloaded(previousHolograms);
            registry.notifyLoaded();
        } catch (IOException | RuntimeException | LinkageError e) {
            try {
                registry.unloadAll();
                if (Files.notExists(staged)) {
                    Files.move(dataPath, staged);
                }
                if (Files.exists(previous)) {
                    Files.move(previous, dataPath);
                }
                registry.restorePrevious(previousHolograms);
                reloadTemplates();
            } catch (IOException | RuntimeException | LinkageError rollbackError) {
                e.addSuppressed(rollbackError);
                FancyHologramsPlugin.get().getFancyLogger().error(
                        "Failed to restore previous hologram data",
                        ThrowableProperty.of(rollbackError)
                );
            }
            throw e;
        }
    }

    /**
     * Gets the timestamp of the last backup file in the backup folder.
     *
     * @return the timestamp of the last backup file, or -1 if no backup files exist
     */
    private long getLastBackupTimestamp() {
        if (!backupFolder.exists()) {
            backupFolder.mkdirs();
        }

        return listBackups().stream()
                .mapToLong(File::lastModified)
                .max()
                .orElse(-1);
    }

    /**
     * Runs the backup task.
     */
    private void runBackupTask() {
        // Check to create a new backup
        long lastBackupTimestamp = getLastBackupTimestamp();
        long backupInterval = FancyHologramsPlugin.get().getConfig().getLong("settings.backups.interval") * 60 * 60 * 1000; // convert hours to milliseconds
        if (System.currentTimeMillis() - lastBackupTimestamp >= backupInterval) {
            BackupResult result = createBackup();
            if (result == BackupResult.CREATED) {
                FancyHologramsPlugin.get().getLogger().info("Created a new backup.");
            } else if (result == BackupResult.FAILED) {
                FancyHologramsPlugin.get().getLogger().warning("Failed to create a new backup.");
            }
        }

        // Check to delete old backups
        long backupRetention = FancyHologramsPlugin.get().getConfig().getLong("settings.backups.retention") * 24 * 60 * 60 * 1000; // convert days to milliseconds
        for (File backupFile : listBackups()) {
            if (System.currentTimeMillis() - backupFile.lastModified() >= backupRetention) {
                if (backupFile.delete()) {
                    FancyHologramsPlugin.get().getLogger().info("Deleted old backup: " + backupFile.getName());
                } else {
                    FancyHologramsPlugin.get().getLogger().warning("Failed to delete old backup: " + backupFile.getName());
                }
            }
        }
    }

    public enum BackupResult {
        CREATED,
        NO_DATA,
        FAILED
    }
}
