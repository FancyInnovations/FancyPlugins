package com.fancyinnovations.fancyholograms.animation;

import com.fancyinnovations.fancyholograms.animation.presets.BounceAnimation;
import com.fancyinnovations.fancyholograms.animation.presets.FloatAnimation;
import com.fancyinnovations.fancyholograms.animation.presets.PulseAnimation;
import com.fancyinnovations.fancyholograms.animation.presets.RotationAnimation;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The available animation presets.
 * A preset supports exactly the settings for which its default settings contain a value.
 */
public enum AnimationPreset {
    ROTATION(
            new RotationAnimation(),
            new AnimationSettings(4000L, AnimationAxis.Y, AnimationDirection.POSITIVE, null, null, null, null)
    ),
    FLOAT(
            new FloatAnimation(),
            new AnimationSettings(3000L, null, null, 0.25, null, null, null)
    ),
    PULSE(
            new PulseAnimation(),
            new AnimationSettings(2000L, null, null, null, 1.0, 1.15, null)
    ),
    BOUNCE(
            new BounceAnimation(),
            new AnimationSettings(1000L, null, null, 0.5, null, null, 0L)
    ),
    ;

    private final HologramAnimation animation;
    private final AnimationSettings defaultSettings;

    AnimationPreset(HologramAnimation animation, AnimationSettings defaultSettings) {
        this.animation = animation;
        this.defaultSettings = defaultSettings;
    }

    public AnimationTimeline createTimeline(AnimationSettings settings, HologramType type) {
        return animation.createTimeline(settings, type);
    }

    public AnimationSettings getDefaultSettings() {
        return defaultSettings;
    }

    public boolean supports(AnimationSetting setting) {
        return setting.get(defaultSettings) != null;
    }

    public List<AnimationSetting> getSupportedSettings() {
        return Arrays.stream(AnimationSetting.values()).filter(this::supports).toList();
    }

    public String getName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
