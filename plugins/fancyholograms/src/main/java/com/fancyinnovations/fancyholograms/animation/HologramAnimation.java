package com.fancyinnovations.fancyholograms.animation;

import com.fancyinnovations.fancyholograms.api.hologram.HologramType;

/**
 * Describes the motion of an animation preset.
 */
@FunctionalInterface
public interface HologramAnimation {

    /**
     * Creates the keyframes for one cycle of the animation.
     *
     * @param settings the settings of the animation, all settings supported by the preset are present
     * @param type     the type of the animated hologram
     */
    AnimationTimeline createTimeline(AnimationSettings settings, HologramType type);
}
