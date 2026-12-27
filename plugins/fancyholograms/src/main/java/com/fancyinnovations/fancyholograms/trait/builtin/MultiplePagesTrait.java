package com.fancyinnovations.fancyholograms.trait.builtin;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.trait.HologramTrait;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitClass;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import org.jetbrains.annotations.ApiStatus;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@ApiStatus.Experimental
@HologramTraitClass(traitName = "multiple_pages_trait")
public class MultiplePagesTrait extends HologramTrait {

    private static final Configuration DEFAULT_CONFIG = new Configuration(
            Mode.CYCLE,
            1000,
            List.of(
                    new Page(List.of("Page 1", "Line 1", "Line 2")),
                    new Page(List.of("Page 2", "Line 1", "Line 2"))
            ));

    private volatile Configuration config = DEFAULT_CONFIG;
    private int currentPageIdx;
    private int nextPageIdx;
    private ScheduledFuture<?> updateTask;
    private boolean registered;
    private boolean updateFailed;
    private long generation;

    public MultiplePagesTrait() {
    }

    @ApiStatus.Internal
    public MultiplePagesTrait(ScheduledExecutorService scheduler) {
        super(scheduler);
    }

    @Override
    public void onAttach() {
        if (!(hologram.getData() instanceof TextHologramData)) {
            throw new IllegalStateException("MultiplePagesTrait requires a text hologram");
        }
    }

    @Override
    public synchronized void onRegister() {
        registered = true;
        reschedule();
    }

    @Override
    public synchronized void onUnregister() {
        registered = false;
        cancelUpdate();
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
            throw new UncheckedIOException("Failed to load configuration for MultiplePagesTrait", e);
        }

        if (currentPageIdx >= config.pages().size()) {
            currentPageIdx = 0;
        }
        reschedule();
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
            throw new UncheckedIOException("Failed to save configuration for MultiplePagesTrait", e);
        }
    }

    private void changeConfig(Configuration config) {
        persist(config);
        this.config = config;
        reschedule();
    }

    private void cancelUpdate() {
        if (updateTask == null) {
            return;
        }

        generation++;
        updateTask.cancel(false);
        updateTask = null;
    }

    private void reschedule() {
        cancelUpdate();
        if (!registered) {
            return;
        }

        nextPageIdx = currentPageIdx;
        updateFailed = false;
        long revision = generation;
        Runnable showPage = () -> updatePage(revision);
        if (config.mode() == Mode.MANUAL) {
            updateTask = hologramThread.schedule(showPage, 0, TimeUnit.MILLISECONDS);
            return;
        }

        updateTask = hologramThread.scheduleWithFixedDelay(showPage, 0, config.cycleDelay(), TimeUnit.MILLISECONDS);
    }

    private synchronized void updatePage(long revision) {
        if (revision != generation) {
            return;
        }

        currentPageIdx = nextPageIdx;
        nextPageIdx = nextPageIndex();
        Page page = config.pages().get(currentPageIdx);
        try {
            hologram.getData(TextHologramData.class).setText(page.lines());
            updateFailed = false;
        } catch (RuntimeException | LinkageError e) {
            if (updateFailed) {
                return;
            }

            updateFailed = true;
            logger.error("Failed to update pages for " + hologram.getData().getName(), ThrowableProperty.of(e));
        }
    }

    private int nextPageIndex() {
        int count = config.pages().size();
        return switch (config.mode()) {
            case CYCLE -> (currentPageIdx + 1) % count;
            case RANDOM -> ThreadLocalRandom.current().nextInt(count);
            case MANUAL -> currentPageIdx;
        };
    }

    public synchronized int getCurrentPageIndex() {
        return currentPageIdx;
    }

    public synchronized void setCurrentPageIndex(int currentPageIdx) {
        this.currentPageIdx = Objects.checkIndex(currentPageIdx, config.pages().size());
        reschedule();
    }

    public Mode getMode() {
        return config.mode();
    }

    public synchronized void setMode(Mode mode) {
        changeConfig(new Configuration(mode, config.cycleDelay(), config.pages()));
    }

    public long getCycleDelay() {
        return config.cycleDelay();
    }

    public synchronized void setCycleDelay(long cycleDelay) {
        changeConfig(new Configuration(config.mode(), cycleDelay, config.pages()));
    }

    public synchronized void setLines(int pageIndex, List<String> lines) {
        List<Page> pages = new ArrayList<>(config.pages());
        pages.set(pageIndex, new Page(lines));
        changeConfig(new Configuration(config.mode(), config.cycleDelay(), pages));
    }

    public List<Page> getPages() {
        return config.pages();
    }

    public enum Mode {
        MANUAL,
        CYCLE,
        RANDOM,
    }

    public record Configuration(
            Mode mode,
            long cycleDelay,
            List<Page> pages
    ) {
        public Configuration {
            Objects.requireNonNull(mode, "mode");
            if (cycleDelay <= 0) {
                throw new IllegalArgumentException("Cycle delay must be positive");
            }
            pages = List.copyOf(pages);
            if (pages.isEmpty()) {
                throw new IllegalArgumentException("At least one page is required");
            }
        }
    }

    public record Page(List<String> lines) {
        public Page {
            lines = List.copyOf(lines);
        }
    }
}
