package com.fancyinnovations.fancyholograms.animation;

/**
 * A pose and the number of ticks the client should take to reach it.
 */
public record AnimationFrame(AnimationPose pose, int durationTicks) {
}
