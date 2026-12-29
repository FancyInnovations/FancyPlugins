package com.fancyinnovations.fancyholograms.animation.presets;

import com.fancyinnovations.fancyholograms.animation.*;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;

/**
 * Smoothly scales the hologram between a minimum and a maximum multiplier of its configured scale.
 */
public final class PulseAnimation implements HologramAnimation {

    @Override
    public AnimationTimeline createTimeline(AnimationSettings settings, HologramType type) {
        int ticks = AnimationTimeline.toTicks(settings.duration());
        int steps = AnimationTimeline.curveSteps(ticks, 4, 20);
        double range = settings.maxScale() - settings.minScale();

        return new AnimationTimeline(AnimationTimeline.sample(ticks, steps, progress ->
                AnimationPose.ofScale(settings.minScale() + range * (1 - Math.cos(2 * Math.PI * progress)) / 2)
        ));
    }
}
