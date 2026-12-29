package com.fancyinnovations.fancyholograms.animation.presets;

import com.fancyinnovations.fancyholograms.animation.*;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import org.joml.Quaternionf;

/**
 * Continuously rotates the hologram around one of its axes.
 */
public final class RotationAnimation implements HologramAnimation {

    /**
     * The client takes the shortest path between two rotations, so every step must stay well below 180 degrees.
     */
    private static final int STEPS = 4;

    /**
     * If the center of the hologram is not on the rotation axis, the translation has to follow a circle.
     * As the client interpolates translations linearly, more steps are needed to keep the center in place.
     */
    private static final int OFF_CENTER_STEPS = 16;

    @Override
    public AnimationTimeline createTimeline(AnimationSettings settings, HologramType type) {
        int ticks = AnimationTimeline.toTicks(settings.duration());
        int steps = Math.min(isCenterOnAxis(settings.axis(), type) ? STEPS : OFF_CENTER_STEPS, ticks / 2);
        double fullRotation = settings.direction() == AnimationDirection.POSITIVE ? 2 * Math.PI : -2 * Math.PI;

        return new AnimationTimeline(AnimationTimeline.sample(ticks, steps, progress -> {
            float angle = (float) (fullRotation * progress);
            return AnimationPose.ofRotation(switch (settings.axis()) {
                case X -> new Quaternionf().rotationX(angle);
                case Y -> new Quaternionf().rotationY(angle);
                case Z -> new Quaternionf().rotationZ(angle);
            });
        }));
    }

    private boolean isCenterOnAxis(AnimationAxis axis, HologramType type) {
        return switch (type) {
            case ITEM -> true;
            case TEXT -> axis == AnimationAxis.Y;
            case BLOCK -> false;
        };
    }
}
