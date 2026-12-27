package com.fancyinnovations.fancyholograms.trait.builtin;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.trait.HologramTrait;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitClass;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import org.jetbrains.annotations.ApiStatus;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@ApiStatus.Experimental
@HologramTraitClass(traitName = "file_content_trait")
public class FileContentTrait extends HologramTrait {

    private volatile Configuration config = new Configuration("", 1000);
    private ScheduledFuture<?> updateTask;
    private boolean registered;
    private boolean readFailed;
    private long generation;

    public FileContentTrait() {
    }

    @ApiStatus.Internal
    public FileContentTrait(ScheduledExecutorService scheduler) {
        super(scheduler);
    }

    @Override
    public void onAttach() {
        if (!(hologram.getData() instanceof TextHologramData)) {
            throw new IllegalStateException("FileContentTrait requires a text hologram");
        }
    }

    @Override
    public synchronized void onRegister() {
        registered = true;
        updateHologram();
    }

    @Override
    public synchronized void onUnregister() {
        registered = false;
        cancelUpdate();
    }

    private void cancelUpdate() {
        if (updateTask == null) {
            return;
        }

        generation++;
        updateTask.cancel(false);
        updateTask = null;
    }

    public synchronized void updateHologram() {
        cancelUpdate();
        if (!registered || config.filePath().isBlank()) {
            return;
        }

        readFailed = false;
        long revision = generation;
        Path path = Path.of(config.filePath());
        Runnable refresh = () -> readFile(path, revision);
        if (config.refreshInterval() <= 0) {
            updateTask = hologramThread.schedule(refresh, 0, TimeUnit.MILLISECONDS);
            return;
        }

        updateTask = hologramThread.scheduleWithFixedDelay(refresh, 0, config.refreshInterval(), TimeUnit.MILLISECONDS);
    }

    private void readFile(Path path, long revision) {
        try {
            if (!Files.isRegularFile(path)) {
                throw new IOException("Not a regular file: " + path);
            }

            applyLines(revision, Files.readAllLines(path));
        } catch (IOException | RuntimeException | LinkageError e) {
            logReadFailure(revision, path, e);
        }
    }

    private synchronized void applyLines(long revision, List<String> lines) {
        if (revision != generation) {
            return;
        }

        hologram.getData(TextHologramData.class).setText(lines);
        readFailed = false;
    }

    private synchronized void logReadFailure(long revision, Path path, Throwable error) {
        if (revision != generation || readFailed) {
            return;
        }

        readFailed = true;
        logger.error("Failed to update hologram from " + path, ThrowableProperty.of(error));
    }

    @Override
    public synchronized void load() {
        if (!hologram.getData().isPersistent()) {
            return;
        }

        try {
            Configuration stored = storage.get(hologram.getData().getName(), Configuration.class);
            if (stored == null) {
                save();
            } else {
                config = stored;
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load configuration for FileContentTrait", e);
        }

        updateHologram();
    }

    @Override
    public synchronized void save() {
        persist(config);
    }

    private void persist(Configuration config) {
        if (hologram == null || !hologram.getData().isPersistent()) {
            return;
        }

        try {
            storage.set(hologram.getData().getName(), config);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to save configuration for FileContentTrait", e);
        }
    }

    public Configuration getConfig() {
        return config;
    }

    public synchronized void setConfig(Configuration config) {
        Objects.requireNonNull(config, "config");
        persist(config);
        this.config = config;
        updateHologram();
    }

    public synchronized void setFilePath(String filePath) {
        setConfig(new Configuration(filePath, config.refreshInterval()));
    }

    public synchronized void setRefreshInterval(long refreshInterval) {
        setConfig(new Configuration(config.filePath(), refreshInterval));
    }

    public record Configuration(
            String filePath,
            long refreshInterval
    ) {
        public Configuration {
            Path.of(filePath);
            if (refreshInterval < -1) {
                throw new IllegalArgumentException("Refresh interval must be non-negative or off");
            }
        }
    }
}
