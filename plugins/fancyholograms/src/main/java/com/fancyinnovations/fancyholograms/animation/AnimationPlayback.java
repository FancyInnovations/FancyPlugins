package com.fancyinnovations.fancyholograms.animation;

import org.jetbrains.annotations.Nullable;

import java.util.function.LongSupplier;

/**
 * Keeps track of the current position in a timeline. The position only depends on the time that has passed,
 * so everyone who watches the same playback sees the same phase of the animation.
 */
public final class AnimationPlayback {

    private static final double NANOS_PER_TICK = AnimationTimeline.MILLIS_PER_TICK * 1_000_000d;

    /**
     * Interpolations last slightly longer than the time until the next keyframe.
     * This way, the motion does not stop for a moment if the next packet arrives late.
     */
    private static final int OVERLAP_TICKS = 1;

    private final LongSupplier nanoClock;
    private AnimationTimeline timeline;
    private double startTick;
    private long startNanos;
    private boolean paused;
    private long lastSegment = -1;

    public AnimationPlayback(AnimationTimeline timeline, boolean paused) {
        this(timeline, paused, System::nanoTime);
    }

    public AnimationPlayback(AnimationTimeline timeline, boolean paused, LongSupplier nanoClock) {
        this.nanoClock = nanoClock;
        this.timeline = timeline;
        this.paused = paused;
        this.startNanos = nanoClock.getAsLong();
    }

    /**
     * Replaces the timeline.
     *
     * @param restart whether to start from the beginning, otherwise the relative progress of the cycle is kept
     */
    public synchronized void setTimeline(AnimationTimeline timeline, boolean restart) {
        double progress = restart ? 0 : getCycleTick(getTick()) / this.timeline.getCycleTicks();
        this.timeline = timeline;
        moveTo(progress * timeline.getCycleTicks());
    }

    public synchronized boolean isPaused() {
        return paused;
    }

    public synchronized void setPaused(boolean paused) {
        moveTo(getTick());
        this.paused = paused;
    }

    /**
     * @return the pose at the current position, to be shown immediately
     */
    public synchronized AnimationFrame getCurrentFrame() {
        return new AnimationFrame(timeline.getPose(getCycleTick(getTick())), 0);
    }

    /**
     * @return the pose at the end of the current segment and the time left to reach it,
     * or the current pose if the playback is paused
     */
    public synchronized AnimationFrame getNextFrame() {
        if (paused) {
            return getCurrentFrame();
        }

        double cycleTick = getCycleTick(getTick());
        AnimationTimeline.Keyframe target = timeline.getSegmentEnd(timeline.getSegment(cycleTick));
        return new AnimationFrame(target.pose(), (int) Math.ceil(target.tick() - cycleTick) + OVERLAP_TICKS);
    }

    /**
     * @return the next frame if a new segment has started since the last call, otherwise null
     */
    public synchronized @Nullable AnimationFrame pollNextFrame() {
        double tick = getTick();
        long cycle = (long) (tick / timeline.getCycleTicks());
        long segment = cycle * timeline.getSegmentCount() + timeline.getSegment(getCycleTick(tick));
        if (segment == lastSegment) {
            return null;
        }

        lastSegment = segment;
        return getNextFrame();
    }

    private void moveTo(double tick) {
        startTick = tick;
        startNanos = nanoClock.getAsLong();
        lastSegment = -1;
    }

    private double getTick() {
        return paused ? startTick : startTick + (nanoClock.getAsLong() - startNanos) / NANOS_PER_TICK;
    }

    private double getCycleTick(double tick) {
        return tick % timeline.getCycleTicks();
    }
}
