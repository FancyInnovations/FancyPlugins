package com.fancyinnovations.fancyholograms.animation;

import com.fancyinnovations.fancyholograms.hologram.HologramImpl;
import com.fancyinnovations.fancyholograms.util.FoliaSchedulerHelper;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Plays an animation on a hologram by sending the next keyframe to all viewers.
 * The state of the animation is only kept here, the data of the hologram is never modified.
 */
public final class HologramAnimator {

    /**
     * The client must have rendered the hologram once before it can interpolate to the next keyframe.
     */
    private static final long SPAWN_SYNC_DELAY_NANOS = TimeUnit.MILLISECONDS.toNanos(100);

    private final HologramImpl hologram;
    private final AnimationPlayback playback;
    private final Map<UUID, Long> spawnedViewers;
    private volatile boolean refreshRequested;
    private DisplayTransformation lastTarget;

    public HologramAnimator(@NotNull HologramImpl hologram, @NotNull AnimationPlayback playback) {
        this.hologram = hologram;
        this.playback = playback;
        this.spawnedViewers = new ConcurrentHashMap<>();
        this.refreshRequested = true;
    }

    public HologramImpl getHologram() {
        return hologram;
    }

    public AnimationPlayback getPlayback() {
        return playback;
    }

    /**
     * Sends the current state of the animation to all viewers in the next tick, even if no new keyframe is due.
     */
    public void requestRefresh() {
        refreshRequested = true;
    }

    /**
     * Must be called after the hologram has been spawned to a player with the current pose.
     */
    public void onSpawn(@NotNull Player player) {
        if (!playback.isPaused()) {
            spawnedViewers.put(player.getUniqueId(), System.nanoTime());
        }
    }

    /**
     * Sends due keyframes. Must only be called from the hologram thread.
     */
    public void tick() {
        boolean refresh = refreshRequested;
        refreshRequested = false;

        AnimationFrame frame = playback.pollNextFrame();
        if (refresh && frame == null) {
            frame = playback.getNextFrame();
        }

        if (frame != null) {
            DisplayTransformation target = hologram.getAnimatedTransformation(frame.pose());
            if (refresh || !target.equals(lastTarget)) {
                sendToViewers(target, frame.durationTicks(), refresh ? null : lastTarget);
                lastTarget = target;
            }
        }

        syncSpawnedViewers();
    }

    private void sendToViewers(DisplayTransformation target, int durationTicks, @Nullable DisplayTransformation previous) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!hologram.isViewer(player)) {
                continue;
            }

            FoliaSchedulerHelper.playerScheduler(player, () ->
                    hologram.sendAnimationFrame(player, this, target, durationTicks, previous)
            );
        }
    }

    private void syncSpawnedViewers() {
        if (spawnedViewers.isEmpty()) {
            return;
        }

        long now = System.nanoTime();
        spawnedViewers.entrySet().removeIf(entry -> {
            if (now - entry.getValue() < SPAWN_SYNC_DELAY_NANOS) {
                return false;
            }

            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                AnimationFrame frame = playback.getNextFrame();
                DisplayTransformation target = hologram.getAnimatedTransformation(frame.pose());
                FoliaSchedulerHelper.playerScheduler(player, () ->
                        hologram.sendAnimationFrame(player, this, target, frame.durationTicks(), null)
                );
            }
            return true;
        });
    }
}
