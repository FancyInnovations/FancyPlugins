package com.fancyinnovations.fancyholograms.trait.builtin;

import com.fancyinnovations.fancyholograms.animation.*;
import com.fancyinnovations.fancyholograms.api.data.DisplayHologramData;
import com.fancyinnovations.fancyholograms.api.trait.HologramTrait;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitClass;
import com.fancyinnovations.fancyholograms.hologram.HologramImpl;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Map;

/**
 * Plays an animation on the hologram. Every preset has its own settings, which are kept when switching between presets.
 */
@ApiStatus.Experimental
@HologramTraitClass(traitName = "animation_trait")
public class AnimationTrait extends HologramTrait {

    private static final AnimationPreset DEFAULT_PRESET = AnimationPreset.FLOAT;

    private final AnimationScheduler scheduler = FancyHologramsPlugin.get().getAnimationScheduler();
    private volatile Configuration config = new Configuration(DEFAULT_PRESET, false, Map.of()).withDefaults();
    private HologramAnimator animator;

    @Override
    public void onAttach() {
        if (!(hologram.getData() instanceof DisplayHologramData)) {
            throw new IllegalStateException("Hologram must be a display hologram to use AnimationTrait");
        }
    }

    @Override
    public void onRegister() {
        start();
    }

    @Override
    public void onUnregister() {
        stop();
    }

    @Override
    public void save() {
        try {
            storage.set(hologram.getData().getName(), config);
        } catch (Exception e) {
            logger.error("Failed to save configuration for AnimationTrait", ThrowableProperty.of(e));
        }
    }

    @Override
    public void load() {
        String name = hologram.getData().getName();
        try {
            Configuration loaded = storage.get(name, Configuration.class);
            if (loaded != null) {
                config = loaded.withDefaults();
                return;
            }

            // Gson also returns null for empty files and JSON null.
            if (storage.getDocument(name) != null) {
                throw new IllegalStateException("Empty animation configuration for " + name);
            }

            config = new Configuration(DEFAULT_PRESET, false, Map.of()).withDefaults();
            save();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load configuration for AnimationTrait", e);
        }
    }

    private synchronized void start() {
        if (animator != null || !(hologram instanceof HologramImpl hologramImpl)) {
            return;
        }

        animator = new HologramAnimator(hologramImpl, new AnimationPlayback(createTimeline(), config.paused()));
        hologramImpl.setAnimator(animator);
        run();
    }

    private synchronized void stop() {
        if (animator == null) {
            return;
        }

        scheduler.remove(animator);
        animator.getHologram().setAnimator(null);
        animator.getHologram().updateForViewers();
        animator = null;
    }

    /**
     * Shows the current state of the animation to all viewers and keeps it running if it is not paused.
     */
    private void run() {
        animator.requestRefresh();
        if (config.paused()) {
            scheduler.remove(animator);
            scheduler.tickOnce(animator);
        } else {
            scheduler.add(animator);
        }
    }

    private AnimationTimeline createTimeline() {
        return config.preset().createTimeline(getSettings(), hologram.getData().getType());
    }

    private synchronized void updateConfig(Configuration newConfig) {
        boolean restart = newConfig.preset() != config.preset();
        config = newConfig;
        save();

        if (animator != null) {
            animator.getPlayback().setTimeline(createTimeline(), restart);
            run();
        }
    }

    public AnimationPreset getPreset() {
        return config.preset();
    }

    /**
     * Switches to another preset and starts it from the beginning.
     */
    public void setPreset(@NotNull AnimationPreset preset) {
        updateConfig(new Configuration(preset, config.paused(), config.settings()));
    }

    /**
     * @return the settings of the active preset
     */
    public AnimationSettings getSettings() {
        return config.settings().get(config.preset());
    }

    /**
     * Changes the settings of the active preset.
     *
     * @throws IllegalArgumentException if a setting is invalid or not supported by the active preset
     */
    public void setSettings(@NotNull AnimationSettings settings) {
        if (!settings.equals(settings.withDefaults(config.preset().getDefaultSettings()))) {
            throw new IllegalArgumentException("Invalid settings for preset " + config.preset().getName() + ": " + settings);
        }

        Map<AnimationPreset, AnimationSettings> newSettings = new EnumMap<>(config.settings());
        newSettings.put(config.preset(), settings);
        updateConfig(new Configuration(config.preset(), config.paused(), newSettings));
    }

    public boolean isPaused() {
        return config.paused();
    }

    /**
     * Freezes the animation in its current pose or continues it from there.
     */
    public synchronized void setPaused(boolean paused) {
        if (paused == config.paused()) {
            return;
        }

        config = new Configuration(config.preset(), paused, config.settings());
        save();

        if (animator != null) {
            animator.getPlayback().setPaused(paused);
            run();
        }
    }

    public Configuration getConfig() {
        return config;
    }

    public record Configuration(
            AnimationPreset preset,
            boolean paused,
            Map<AnimationPreset, AnimationSettings> settings
    ) {

        /**
         * Replaces everything that is missing or invalid, e.g. because the file has been edited manually.
         */
        private Configuration withDefaults() {
            Map<AnimationPreset, AnimationSettings> completeSettings = new EnumMap<>(AnimationPreset.class);
            for (AnimationPreset p : AnimationPreset.values()) {
                AnimationSettings s = settings == null ? null : settings.get(p);
                completeSettings.put(p, s == null ? p.getDefaultSettings() : s.withDefaults(p.getDefaultSettings()));
            }

            return new Configuration(preset == null ? DEFAULT_PRESET : preset, paused, completeSettings);
        }
    }
}
