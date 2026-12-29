package com.fancyinnovations.fancyholograms.animation.presets;

import com.fancyinnovations.fancyholograms.animation.*;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;

import java.util.List;

/**
 * Lets the hologram jump. The height follows a parabola, like an object that is only affected by gravity.
 */
public final class BounceAnimation implements HologramAnimation {

    @Override
    public AnimationTimeline createTimeline(AnimationSettings settings, HologramType type) {
        int ticks = AnimationTimeline.toTicks(settings.duration());
        int steps = AnimationTimeline.curveSteps(ticks, 2, 8);

        List<AnimationTimeline.Keyframe> keyframes = AnimationTimeline.sample(ticks, steps, progress ->
                AnimationPose.ofHeight(settings.height() * 4 * progress * (1 - progress))
        );

        int delayTicks = AnimationTimeline.toTicks(settings.delay());
        if (delayTicks > 0) {
            keyframes.add(new AnimationTimeline.Keyframe(ticks + delayTicks, AnimationPose.ofHeight(0)));
        }

        return new AnimationTimeline(keyframes);
    }
}
