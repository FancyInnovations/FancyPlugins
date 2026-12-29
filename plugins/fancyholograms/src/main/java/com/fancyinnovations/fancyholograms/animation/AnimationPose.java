package com.fancyinnovations.fancyholograms.animation;

import org.joml.Quaternionf;

/**
 * A change relative to the configured transformation of a hologram.
 *
 * @param height   upwards offset in blocks
 * @param rotation rotation around the center of the hologram
 * @param scale    scale multiplier
 */
public record AnimationPose(float height, Quaternionf rotation, float scale) {

    public static AnimationPose ofHeight(double height) {
        return new AnimationPose((float) height, new Quaternionf(), 1);
    }

    public static AnimationPose ofRotation(Quaternionf rotation) {
        return new AnimationPose(0, rotation, 1);
    }

    public static AnimationPose ofScale(double scale) {
        return new AnimationPose(0, new Quaternionf(), (float) scale);
    }

    /**
     * Interpolates between two poses the same way the client does.
     */
    public AnimationPose interpolate(AnimationPose target, float progress) {
        return new AnimationPose(
                height + (target.height - height) * progress,
                rotation.slerp(target.rotation, progress, new Quaternionf()),
                scale + (target.scale - scale) * progress
        );
    }
}
