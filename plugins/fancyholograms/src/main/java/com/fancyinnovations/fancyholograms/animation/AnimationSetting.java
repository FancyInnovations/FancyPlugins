package com.fancyinnovations.fancyholograms.animation;

import java.util.Locale;
import java.util.function.Function;

/**
 * A setting that can be configured on an animation preset.
 * Which settings are available depends on the preset, see {@link AnimationPreset#supports(AnimationSetting)}.
 */
public enum AnimationSetting {
    DURATION(AnimationSettings::duration),
    AXIS(AnimationSettings::axis),
    DIRECTION(AnimationSettings::direction),
    HEIGHT(AnimationSettings::height),
    MIN_SCALE(AnimationSettings::minScale),
    MAX_SCALE(AnimationSettings::maxScale),
    DELAY(AnimationSettings::delay),
    ;

    private final Function<AnimationSettings, Object> getter;

    AnimationSetting(Function<AnimationSettings, Object> getter) {
        this.getter = getter;
    }

    /**
     * @return the value of this setting, or null if it is not set
     */
    public Object get(AnimationSettings settings) {
        return getter.apply(settings);
    }

    public String getName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
