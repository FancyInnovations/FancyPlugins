package com.fancyinnovations.fancyholograms.animation;

import org.jetbrains.annotations.Nullable;

/**
 * The settings of an animation preset. Settings that the preset does not support are null.
 *
 * @param duration  duration of one animation cycle in milliseconds
 * @param axis      axis to rotate around
 * @param direction direction of the rotation
 * @param height    height of the movement in blocks
 * @param minScale  smallest scale multiplier
 * @param maxScale  largest scale multiplier
 * @param delay     delay between two cycles in milliseconds
 */
public record AnimationSettings(
        @Nullable Long duration,
        @Nullable AnimationAxis axis,
        @Nullable AnimationDirection direction,
        @Nullable Double height,
        @Nullable Double minScale,
        @Nullable Double maxScale,
        @Nullable Long delay
) {

    public static final long MIN_DURATION = 500;
    public static final long MAX_DURATION = 3_600_000;
    public static final double MIN_HEIGHT = 0.01;
    public static final double MAX_HEIGHT = 64;
    public static final double MIN_SCALE = 0.01;
    public static final double MAX_SCALE = 50;

    public static boolean isValidDuration(long duration) {
        return duration >= MIN_DURATION && duration <= MAX_DURATION;
    }

    public static boolean isValidDelay(long delay) {
        return delay >= 0 && delay <= MAX_DURATION;
    }

    public static boolean isValidHeight(double height) {
        return height >= MIN_HEIGHT && height <= MAX_HEIGHT;
    }

    public static boolean isValidScale(double scale) {
        return scale >= MIN_SCALE && scale <= MAX_SCALE;
    }

    /**
     * Replaces missing and invalid values with the given defaults and drops all settings without a default.
     */
    public AnimationSettings withDefaults(AnimationSettings defaults) {
        boolean validScales = minScale != null && maxScale != null
                && isValidScale(minScale) && isValidScale(maxScale) && minScale <= maxScale;

        return new AnimationSettings(
                defaults.duration != null && duration != null && isValidDuration(duration) ? duration : defaults.duration,
                defaults.axis != null && axis != null ? axis : defaults.axis,
                defaults.direction != null && direction != null ? direction : defaults.direction,
                defaults.height != null && height != null && isValidHeight(height) ? height : defaults.height,
                defaults.minScale != null && validScales ? minScale : defaults.minScale,
                defaults.maxScale != null && validScales ? maxScale : defaults.maxScale,
                defaults.delay != null && delay != null && isValidDelay(delay) ? delay : defaults.delay
        );
    }

    public AnimationSettings withDuration(long duration) {
        return new AnimationSettings(duration, axis, direction, height, minScale, maxScale, delay);
    }

    public AnimationSettings withAxis(AnimationAxis axis) {
        return new AnimationSettings(duration, axis, direction, height, minScale, maxScale, delay);
    }

    public AnimationSettings withDirection(AnimationDirection direction) {
        return new AnimationSettings(duration, axis, direction, height, minScale, maxScale, delay);
    }

    public AnimationSettings withHeight(double height) {
        return new AnimationSettings(duration, axis, direction, height, minScale, maxScale, delay);
    }

    public AnimationSettings withMinScale(double minScale) {
        return new AnimationSettings(duration, axis, direction, height, minScale, maxScale, delay);
    }

    public AnimationSettings withMaxScale(double maxScale) {
        return new AnimationSettings(duration, axis, direction, height, minScale, maxScale, delay);
    }

    public AnimationSettings withDelay(long delay) {
        return new AnimationSettings(duration, axis, direction, height, minScale, maxScale, delay);
    }
}
