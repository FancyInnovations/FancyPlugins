package com.fancyinnovations.fancyholograms.animation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;

/**
 * The keyframes of one animation cycle. The client interpolates linearly between them.
 * The first keyframe is at tick 0 and the last one at the end of the cycle, where the animation starts over.
 */
public final class AnimationTimeline {

    public static final int MILLIS_PER_TICK = 50;

    private final List<Keyframe> keyframes;

    public AnimationTimeline(List<Keyframe> keyframes) {
        if (keyframes.size() < 2 || keyframes.getFirst().tick() != 0) {
            throw new IllegalArgumentException("A timeline needs at least two keyframes and must start at tick 0");
        }

        for (int i = 1; i < keyframes.size(); i++) {
            if (keyframes.get(i).tick() <= keyframes.get(i - 1).tick()) {
                throw new IllegalArgumentException("Keyframes must be in ascending order");
            }
        }

        this.keyframes = List.copyOf(keyframes);
    }

    /**
     * Creates evenly spaced keyframes for a motion.
     *
     * @param ticks  duration of the motion
     * @param steps  number of segments, must not be greater than the duration
     * @param motion provides the pose for a progress between 0 and 1
     */
    public static List<Keyframe> sample(int ticks, int steps, DoubleFunction<AnimationPose> motion) {
        List<Keyframe> keyframes = new ArrayList<>(steps + 1);
        for (int i = 0; i <= steps; i++) {
            int tick = Math.round((float) i * ticks / steps);
            keyframes.add(new Keyframe(tick, motion.apply((double) tick / ticks)));
        }
        return keyframes;
    }

    /**
     * Calculates the number of segments needed for a curved motion.
     * The result is always even, so that the turning point in the middle of the motion has its own keyframe.
     */
    public static int curveSteps(int ticks, int ticksPerStep, int maxSteps) {
        return Math.clamp(ticks / ticksPerStep, 4, maxSteps) / 2 * 2;
    }

    public static int toTicks(long millis) {
        return Math.toIntExact(Math.round((double) millis / MILLIS_PER_TICK));
    }

    public int getCycleTicks() {
        return keyframes.getLast().tick();
    }

    public int getSegmentCount() {
        return keyframes.size() - 1;
    }

    /**
     * @param tick position within the cycle
     * @return the index of the keyframe the segment at the given position starts with
     */
    public int getSegment(double tick) {
        for (int i = getSegmentCount() - 1; i > 0; i--) {
            if (tick >= keyframes.get(i).tick()) {
                return i;
            }
        }
        return 0;
    }

    /**
     * @return the keyframe at which the given segment ends
     */
    public Keyframe getSegmentEnd(int segment) {
        return keyframes.get(segment + 1);
    }

    /**
     * @param tick position within the cycle
     */
    public AnimationPose getPose(double tick) {
        int segment = getSegment(tick);
        Keyframe from = keyframes.get(segment);
        Keyframe to = keyframes.get(segment + 1);
        double progress = (tick - from.tick()) / (to.tick() - from.tick());
        return from.pose().interpolate(to.pose(), (float) progress);
    }

    public List<Keyframe> getKeyframes() {
        return keyframes;
    }

    public record Keyframe(int tick, AnimationPose pose) {
    }
}
