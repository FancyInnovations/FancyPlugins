package com.fancyinnovations.fancyholograms.animation.presets;

import com.fancyinnovations.fancyholograms.animation.*;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;

/**
 * Smoothly moves the hologram up and back down to its configured position.
 */
public final class FloatAnimation implements HologramAnimation {

    @Override
    public AnimationTimeline createTimeline(AnimationSettings settings, HologramType type) {
        int ticks = AnimationTimeline.toTicks(settings.duration());
        int steps = AnimationTimeline.curveSteps(ticks, 4, 20);

        return new AnimationTimeline(AnimationTimeline.sample(ticks, steps, progress ->
                AnimationPose.ofHeight(settings.height() * (1 - Math.cos(2 * Math.PI * progress)) / 2)
        ));
    }
}
