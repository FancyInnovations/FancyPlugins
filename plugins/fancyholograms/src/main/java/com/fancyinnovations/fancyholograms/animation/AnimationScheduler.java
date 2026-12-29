package com.fancyinnovations.fancyholograms.animation;

import de.oliver.fancyanalytics.logger.ExtendedFancyLogger;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Drives all running animations with a single task, which only exists while there is something to animate.
 */
public final class AnimationScheduler {

    private final ScheduledExecutorService hologramThread;
    private final ExtendedFancyLogger logger;
    private final Set<HologramAnimator> animators;
    private ScheduledFuture<?> task;
    private boolean shutdown;

    public AnimationScheduler(@NotNull ScheduledExecutorService hologramThread, @NotNull ExtendedFancyLogger logger) {
        this.hologramThread = hologramThread;
        this.logger = logger;
        this.animators = ConcurrentHashMap.newKeySet();
    }

    public synchronized void add(@NotNull HologramAnimator animator) {
        if (shutdown) {
            return;
        }

        animators.add(animator);
        if (task == null) {
            task = hologramThread.scheduleAtFixedRate(
                    this::tick,
                    0,
                    AnimationTimeline.MILLIS_PER_TICK,
                    TimeUnit.MILLISECONDS
            );
        }
    }

    public synchronized void remove(@NotNull HologramAnimator animator) {
        animators.remove(animator);
        if (animators.isEmpty() && task != null) {
            task.cancel(false);
            task = null;
        }
    }

    /**
     * Runs a single tick of an animator that does not need to be driven continuously, e.g. because it is paused.
     */
    public synchronized void tickOnce(@NotNull HologramAnimator animator) {
        if (!shutdown) {
            hologramThread.execute(() -> tick(animator));
        }
    }

    public synchronized void shutdown() {
        shutdown = true;
        animators.clear();
        if (task != null) {
            task.cancel(false);
            task = null;
        }
    }

    private void tick() {
        for (HologramAnimator animator : animators) {
            tick(animator);
        }
    }

    private void tick(HologramAnimator animator) {
        try {
            animator.tick();
        } catch (RuntimeException e) {
            // stop the broken animation, so that it neither affects other animations nor floods the console
            remove(animator);
            logger.error("Failed to animate hologram " + animator.getHologram().getData().getName(), ThrowableProperty.of(e));
        }
    }
}
