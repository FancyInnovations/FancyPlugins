package com.fancyinnovations.fancyholograms.tests.mocks;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.*;

/**
 * Runs scheduled tasks only when the test advances them, without starting a worker thread.
 */
public final class TestScheduler extends ScheduledThreadPoolExecutor {

    private final Queue<Task> tasks = new ArrayDeque<>();

    public TestScheduler() {
        super(1, task -> {
            throw new UnsupportedOperationException("Tests must run scheduled tasks manually");
        });
    }

    @Override
    public ScheduledFuture<?> schedule(Runnable command, long delay, TimeUnit unit) {
        return scheduleTask(command, delay, 0, unit, false);
    }

    @Override
    public ScheduledFuture<?> scheduleWithFixedDelay(Runnable command, long initialDelay, long delay, TimeUnit unit) {
        if (delay <= 0) {
            throw new IllegalArgumentException("Delay must be positive");
        }
        return scheduleTask(command, initialDelay, delay, unit, true);
    }

    @Override
    public ScheduledFuture<?> scheduleAtFixedRate(Runnable command, long initialDelay, long period, TimeUnit unit) {
        if (period <= 0) {
            throw new IllegalArgumentException("Period must be positive");
        }
        return scheduleTask(command, initialDelay, period, unit, false);
    }

    private Task scheduleTask(Runnable command, long delay, long interval, TimeUnit unit, boolean fixedDelay) {
        Task task = new Task(command, unit.toNanos(delay), unit.toNanos(interval), fixedDelay);
        tasks.add(task);
        return task;
    }

    public int pendingTasks() {
        tasks.removeIf(Task::isCancelled);
        return tasks.size();
    }

    public List<Runnable> pendingCommands() {
        return tasks.stream().filter(task -> !task.isCancelled()).map(task -> task.command).toList();
    }

    @Override
    public List<Runnable> shutdownNow() {
        List<Runnable> pending = pendingCommands();
        tasks.forEach(task -> task.cancel(false));
        tasks.clear();
        super.shutdownNow();
        return pending;
    }

    public long initialDelay(TimeUnit unit) {
        return tasks.element().getDelay(unit);
    }

    public long interval(TimeUnit unit) {
        return unit.convert(tasks.element().interval, TimeUnit.NANOSECONDS);
    }

    public boolean isFixedDelay() {
        return tasks.element().fixedDelay;
    }

    public void runNext() {
        tasks.removeIf(Task::isCancelled);
        Task task = tasks.remove();
        if (task.runOnce()) {
            tasks.add(task);
        }
    }

    public void runPending() {
        for (Task task : List.copyOf(tasks)) {
            if (tasks.remove(task) && !task.isCancelled() && task.runOnce()) {
                tasks.add(task);
            }
        }
    }

    private static final class Task extends FutureTask<Void> implements ScheduledFuture<Void> {

        private final Runnable command;
        private final long delay;
        private final long interval;
        private final boolean fixedDelay;

        private Task(Runnable command, long delay, long interval, boolean fixedDelay) {
            super(command, null);
            this.command = command;
            this.delay = delay;
            this.interval = interval;
            this.fixedDelay = fixedDelay;
        }

        private boolean runOnce() {
            if (interval > 0) {
                return runAndReset();
            }
            run();
            return false;
        }

        @Override
        protected void setException(Throwable error) {
            super.setException(error);
            throw new AssertionError("Scheduled task failed", error);
        }

        @Override
        public long getDelay(TimeUnit unit) {
            return unit.convert(delay, TimeUnit.NANOSECONDS);
        }

        @Override
        public int compareTo(Delayed other) {
            return Long.compare(delay, other.getDelay(TimeUnit.NANOSECONDS));
        }
    }
}
