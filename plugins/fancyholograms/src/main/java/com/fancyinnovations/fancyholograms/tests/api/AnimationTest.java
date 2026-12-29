package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.animation.*;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import com.fancyinnovations.fancyholograms.hologram.HologramImpl;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.tests.mocks.TestScheduler;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static de.oliver.plugintests.Expectable.expect;

public class AnimationTest {

    private static final float EPSILON = 0.001f;

    private long nanos;

    @FPBeforeEach
    public void setUp(Player player) {
        nanos = 0;
    }

    @FPTest(name = "Test default settings are valid and complete")
    public void testDefaultSettings(Player player) {
        for (AnimationPreset preset : AnimationPreset.values()) {
            AnimationSettings defaults = preset.getDefaultSettings();
            expect(defaults.withDefaults(defaults)).toEqual(defaults);
            expect(preset.supports(AnimationSetting.DURATION)).toBe(true);
        }
        expect(AnimationPreset.ROTATION.supports(AnimationSetting.HEIGHT)).toBe(false);
        expect(AnimationPreset.BOUNCE.supports(AnimationSetting.DELAY)).toBe(true);
    }

    @FPTest(name = "Test invalid settings are replaced by defaults")
    public void testInvalidSettings(Player player) {
        AnimationSettings defaults = AnimationPreset.PULSE.getDefaultSettings();

        AnimationSettings broken = new AnimationSettings(1L, AnimationAxis.X, null, 5d, 3d, 2d, -1L);
        expect(broken.withDefaults(defaults)).toEqual(defaults);

        AnimationSettings notANumber = defaults.withMaxScale(Double.NaN);
        expect(notANumber.withDefaults(defaults)).toEqual(defaults);
    }

    @FPTest(name = "Test timelines of all presets for all durations")
    public void testTimelines(Player player) {
        for (AnimationPreset preset : AnimationPreset.values()) {
            for (HologramType type : HologramType.values()) {
                for (long duration = AnimationSettings.MIN_DURATION; duration <= 20_000; duration += 50) {
                    AnimationTimeline timeline = preset.createTimeline(preset.getDefaultSettings().withDuration(duration), type);
                    expect((long) timeline.getCycleTicks() * AnimationTimeline.MILLIS_PER_TICK).toEqual(duration);

                    // the end of the cycle must match the start of the next one
                    expectSamePose(timeline.getPose(0), timeline.getKeyframes().getLast().pose());
                }
                preset.createTimeline(preset.getDefaultSettings().withDuration(AnimationSettings.MAX_DURATION), type);
            }
        }
    }

    @FPTest(name = "Timelines require at least two strictly increasing keyframes starting at zero")
    public void testInvalidKeyframes(Player player) {
        AnimationTimeline.Keyframe start = new AnimationTimeline.Keyframe(0, AnimationPose.ofHeight(0));
        AnimationTimeline.Keyframe middle = new AnimationTimeline.Keyframe(5, AnimationPose.ofHeight(1));
        AnimationTimeline.Keyframe end = new AnimationTimeline.Keyframe(10, AnimationPose.ofHeight(0));

        for (List<AnimationTimeline.Keyframe> frames : List.of(
                List.of(start),
                List.of(middle, end),
                List.of(start, middle, middle),
                List.of(start, end, middle)
        )) {
            expect((Runnable) () -> new AnimationTimeline(frames)).toThrow(IllegalArgumentException.class);
        }
    }

    @FPTest(name = "Test rotation is a continuous full turn")
    public void testRotation(Player player) {
        for (HologramType type : HologramType.values()) {
            for (AnimationAxis axis : AnimationAxis.values()) {
                for (AnimationDirection direction : AnimationDirection.values()) {
                    for (long duration : new long[]{AnimationSettings.MIN_DURATION, 750, 4000, 60_000}) {
                        checkFullTurn(new AnimationSettings(duration, axis, direction, null, null, null, null), type);
                    }
                }
            }
        }
    }

    private void checkFullTurn(AnimationSettings settings, HologramType type) {
        AnimationTimeline timeline = AnimationPreset.ROTATION.createTimeline(settings, type);
        Vector3f axis = switch (settings.axis()) {
            case X -> new Vector3f(1, 0, 0);
            case Y -> new Vector3f(0, 1, 0);
            case Z -> new Vector3f(0, 0, 1);
        };
        float sign = settings.direction() == AnimationDirection.POSITIVE ? 1 : -1;
        float anglePerTick = (float) (2 * Math.PI / timeline.getCycleTicks());

        // follow the interpolation of the client and measure every single step
        for (int tick = 0; tick < timeline.getCycleTicks(); tick++) {
            Quaternionf from = timeline.getPose(tick).rotation();
            Quaternionf to = timeline.getPose(tick + 0.999).rotation();
            Quaternionf expected = new Quaternionf().rotationAxis(sign * anglePerTick * 0.999f, axis).mul(from);
            expectClose(Math.abs(expected.dot(to)), 1);
        }
    }

    @FPTest(name = "Test float moves up and back down")
    public void testFloat(Player player) {
        AnimationTimeline timeline = AnimationPreset.FLOAT.createTimeline(AnimationPreset.FLOAT.getDefaultSettings(), HologramType.TEXT);
        expect(timeline.getCycleTicks()).toBe(60);
        expectClose(timeline.getPose(0).height(), 0);
        expectClose(timeline.getPose(30).height(), 0.25f);

        // slow at the turning points, fast in between
        float startSpeed = timeline.getPose(2).height() - timeline.getPose(0).height();
        float middleSpeed = timeline.getPose(16).height() - timeline.getPose(14).height();
        expect(middleSpeed).toBeGreaterThan(startSpeed * 2);
    }

    @FPTest(name = "Test pulse stays between min and max scale")
    public void testPulse(Player player) {
        AnimationTimeline timeline = AnimationPreset.PULSE.createTimeline(AnimationPreset.PULSE.getDefaultSettings(), HologramType.ITEM);
        expectClose(timeline.getPose(0).scale(), 1);
        expectClose(timeline.getPose(20).scale(), 1.15f);
    }

    @FPTest(name = "Test bounce waits between jumps")
    public void testBounce(Player player) {
        AnimationSettings settings = AnimationPreset.BOUNCE.getDefaultSettings().withDelay(1000);
        AnimationTimeline timeline = AnimationPreset.BOUNCE.createTimeline(settings, HologramType.BLOCK);
        expect(timeline.getCycleTicks()).toBe(40);
        expectClose(timeline.getPose(10).height(), 0.5f);
        expectClose(timeline.getPose(20).height(), 0);
        expectClose(timeline.getPose(30).height(), 0);

        // fast on the ground, slow at the top
        float groundSpeed = timeline.getPose(2).height() - timeline.getPose(0).height();
        float topSpeed = timeline.getPose(10).height() - timeline.getPose(8).height();
        expect(groundSpeed).toBeGreaterThan(topSpeed * 2);
    }

    @FPTest(name = "Test playback only polls new segments")
    public void testPlaybackPolling(Player player) {
        AnimationPlayback playback = createRotationPlayback();
        int segmentTicks = 20;

        int frames = 0;
        for (int tick = 0; tick < 160; tick++) {
            AnimationFrame frame = playback.pollNextFrame();
            if (frame != null) {
                frames++;
                expect(frame.durationTicks()).toBe(segmentTicks + 1);
            }
            advance(1);
        }
        expect(frames).toBe(8);

        // late viewers get the same target with the remaining duration
        advance(5);
        expect(playback.getNextFrame().durationTicks()).toBe(segmentTicks - 5 + 1);
    }

    @FPTest(name = "Missed cycles skip stale frames and round the remaining interpolation time up")
    public void testMissedCycles(Player player) {
        AnimationPlayback playback = createRotationPlayback();
        AnimationFrame first = playback.pollNextFrame();
        expect(playback.pollNextFrame()).toBeNull();

        // Three full turns and another 5.5 ticks into the first 20-tick segment.
        advance(3 * 80 + 5);
        nanos += 25_000_000L;
        AnimationFrame current = playback.pollNextFrame();
        expectSamePose(current.pose(), first.pose());
        expect(current.durationTicks()).toEqual(16);
        expect(playback.pollNextFrame()).toBeNull();
    }

    @FPTest(name = "A paused animation sends a single still frame until resumed")
    public void testStartPaused(Player player) {
        AnimationPreset preset = AnimationPreset.FLOAT;
        AnimationTimeline timeline = preset.createTimeline(preset.getDefaultSettings(), HologramType.TEXT);
        AnimationPlayback playback = new AnimationPlayback(timeline, true, () -> nanos);

        AnimationFrame initial = playback.pollNextFrame();
        expect(initial.durationTicks()).toEqual(0);
        advance(30);
        expect(playback.pollNextFrame()).toBeNull();
        expectSamePose(playback.getCurrentFrame().pose(), initial.pose());

        playback.setPaused(false);
        expect(playback.pollNextFrame().durationTicks()).toBeGreaterThan(0);
        advance(30);
        expectClose(playback.getCurrentFrame().pose().height(), 0.25f);
    }

    @FPTest(name = "Test pause freezes and resume continues")
    public void testPause(Player player) {
        AnimationPlayback playback = createRotationPlayback();
        advance(30);
        AnimationPose before = playback.getCurrentFrame().pose();

        playback.setPaused(true);
        advance(1000);
        expect(playback.isPaused()).toBe(true);
        expectSamePose(playback.getCurrentFrame().pose(), before);
        expectSamePose(playback.getNextFrame().pose(), before);

        playback.setPaused(false);
        expectSamePose(playback.getCurrentFrame().pose(), before);
        advance(10);
        expectClose(playback.getCurrentFrame().pose().rotation().angle(), (float) Math.PI);
    }

    @FPTest(name = "Test changing the timeline keeps the progress")
    public void testChangeTimeline(Player player) {
        AnimationPlayback playback = createRotationPlayback();
        advance(20);
        AnimationPose before = playback.getCurrentFrame().pose();

        AnimationSettings slower = AnimationPreset.ROTATION.getDefaultSettings().withDuration(8000);
        playback.setTimeline(AnimationPreset.ROTATION.createTimeline(slower, HologramType.ITEM), false);
        expectSamePose(playback.getCurrentFrame().pose(), before);
        expect(playback.pollNextFrame()).toBeDefined();

        playback.setTimeline(AnimationPreset.ROTATION.createTimeline(slower, HologramType.ITEM), true);
        expectClose(playback.getCurrentFrame().pose().rotation().angle(), 0);
    }

    @FPTest(name = "Animations share one tick task until the last animator is removed")
    public void testSharedAnimationTask(Player player) {
        TestScheduler scheduler = new TestScheduler();
        AnimationScheduler animations = new AnimationScheduler(scheduler, FancyHologramsPlugin.get().getFancyLogger());
        HologramAnimator first = createAnimator(player);
        HologramAnimator second = createAnimator(player);

        animations.add(first);
        animations.add(first);
        animations.add(second);
        expect(scheduler.pendingTasks()).toEqual(1);
        expect(scheduler.isFixedDelay()).toBe(false);
        expect(scheduler.interval(TimeUnit.MILLISECONDS)).toEqual(50L);
        scheduler.runNext();
        expect(first.getPlayback().pollNextFrame()).toBeNull();
        expect(second.getPlayback().pollNextFrame()).toBeNull();

        animations.remove(first);
        expect(scheduler.pendingTasks()).toEqual(1);
        advance(20);
        scheduler.runNext();
        expect(first.getPlayback().pollNextFrame()).toBeDefined();
        expect(second.getPlayback().pollNextFrame()).toBeNull();
        animations.remove(second);
        expect(scheduler.pendingTasks()).toEqual(0);
    }

    @FPTest(name = "A single tick leaves no repeating task and shutdown prevents new work")
    public void testAnimationShutdown(Player player) {
        TestScheduler scheduler = new TestScheduler();
        AnimationScheduler animations = new AnimationScheduler(scheduler, FancyHologramsPlugin.get().getFancyLogger());
        HologramAnimator animator = createAnimator(player);
        animator.getPlayback().setPaused(true);
        animations.tickOnce(animator);
        scheduler.runNext();
        expect(animator.getPlayback().pollNextFrame()).toBeNull();
        expect(scheduler.pendingTasks()).toEqual(0);

        animator.getPlayback().setPaused(false);
        animations.add(animator);
        expect(scheduler.pendingTasks()).toEqual(1);
        animations.shutdown();
        animations.add(animator);
        animations.tickOnce(animator);
        expect(scheduler.pendingTasks()).toEqual(0);
    }

    private HologramAnimator createAnimator(Player player) {
        ItemHologramData data = new ItemHologramData(UUID.randomUUID().toString(), player.getLocation());
        data.setPersistent(false);
        return new HologramAnimator(new HologramImpl(data), createRotationPlayback());
    }

    @FPTest(name = "Test transformation is relative and keeps the center in place")
    public void testTransformation(Player player) {
        Vector3f up = new Vector3f(0, 1, 0);
        Vector3f center = new Vector3f(0.5f);
        DisplayTransformation base = new DisplayTransformation(
                new Vector3f(1, 2, 3),
                new Quaternionf().rotationY(0.7f).rotateX(0.3f),
                new Vector3f(2, 1, 0.5f)
        );
        Vector3f baseCenter = transform(base, center);

        DisplayTransformation raised = base.apply(AnimationPose.ofHeight(0.5), up, center);
        expectClose(raised.translation(), new Vector3f(1, 2.5f, 3));
        expectClose(raised.scale(), base.scale());

        for (AnimationPose pose : List.of(
                AnimationPose.ofRotation(new Quaternionf().rotationZ(1.2f)),
                AnimationPose.ofScale(1.7)
        )) {
            expectClose(transform(base.apply(pose, up, center), center), baseCenter);
        }

        // the configured transformation must not be modified
        expectClose(base.translation(), new Vector3f(1, 2, 3));
        expectClose(base.scale(), new Vector3f(2, 1, 0.5f));
    }

    @FPTest(name = "Test center of a rotating block stays in place while interpolating")
    public void testBlockRotationCenter(Player player) {
        Vector3f up = new Vector3f(0, 1, 0);
        Vector3f center = new Vector3f(0.5f);
        DisplayTransformation base = new DisplayTransformation(new Vector3f(), new Quaternionf(), new Vector3f(1));
        AnimationTimeline timeline = AnimationPreset.ROTATION.createTimeline(AnimationPreset.ROTATION.getDefaultSettings(), HologramType.BLOCK);

        for (int i = 0; i < timeline.getSegmentCount(); i++) {
            DisplayTransformation from = base.apply(timeline.getKeyframes().get(i).pose(), up, center);
            DisplayTransformation to = base.apply(timeline.getSegmentEnd(i).pose(), up, center);
            DisplayTransformation middle = new DisplayTransformation(
                    from.translation().lerp(to.translation(), 0.5f, new Vector3f()),
                    from.leftRotation().slerp(to.leftRotation(), 0.5f, new Quaternionf()),
                    from.scale()
            );
            expect(transform(middle, center).distance(center)).toBeLessThan(0.02f);
        }
    }

    private AnimationPlayback createRotationPlayback() {
        AnimationTimeline timeline = AnimationPreset.ROTATION.createTimeline(AnimationPreset.ROTATION.getDefaultSettings(), HologramType.ITEM);
        return new AnimationPlayback(timeline, false, () -> nanos);
    }

    private void advance(int ticks) {
        nanos += ticks * AnimationTimeline.MILLIS_PER_TICK * 1_000_000L;
    }

    private Vector3f transform(DisplayTransformation transformation, Vector3f point) {
        Vector3f scaled = point.mul(transformation.scale(), new Vector3f());
        return transformation.leftRotation().transform(scaled).add(transformation.translation());
    }

    private void expectSamePose(AnimationPose actual, AnimationPose expected) {
        expectClose(actual.height(), expected.height());
        expectClose(actual.scale(), expected.scale());
        expectClose(Math.abs(actual.rotation().dot(expected.rotation())), 1);
    }

    private void expectClose(Vector3f actual, Vector3f expected) {
        expect(actual.distance(expected)).toBeLessThan(EPSILON);
    }

    private void expectClose(float actual, float expected) {
        expect(Math.abs(actual - expected)).toBeLessThan(EPSILON);
    }
}
