package com.fancyinnovations.fancyworlds.pregen;

import com.fancyinnovations.fancyworlds.main.FancyWorldsPlugin;
import com.fancyinnovations.fancyworlds.worlds.storage.json.PreGenData;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import static com.fancyinnovations.fancyworlds.pregen.WorldPreGenerator.MAX_CONCURRENT_CHUNK_REQUESTS;

public class PreGenJob {

    private final World world;
    private final UUID worldId;
    private final int radius;
    private final int centerX;
    private final int centerZ;
    private final ChunkIterator chunks;
    private final Consumer<WorldPreGenerator.CompletionResult> onCompletion;
    private final AtomicBoolean completed = new AtomicBoolean();
    private final AtomicBoolean nextBatchScheduled = new AtomicBoolean();
    private final AtomicInteger inFlight = new AtomicInteger();
    private final AtomicLong completedChunks;
    private final AtomicInteger failedChunks;
    private final long totalChunks;
    private final long sessionStartTime;
    private final long sessionStartCompletedChunks;

    public PreGenJob(
            World world,
            int radius,
            Consumer<WorldPreGenerator.CompletionResult> onCompletion
    ) {
        this(
                world,
                radius,
                world.getSpawnLocation().getBlockX(),
                world.getSpawnLocation().getBlockZ(),
                ChunkIterator.toChunkCoordinate(world.getSpawnLocation().getBlockX() - (long) radius),
                ChunkIterator.toChunkCoordinate(world.getSpawnLocation().getBlockZ() - (long) radius),
                0,
                0,
                ChunkIterator.countTotalChunks(world.getSpawnLocation().getBlockX(), world.getSpawnLocation().getBlockZ(), radius),
                onCompletion
        );
    }

    public PreGenJob(
            World world,
            int radius,
            int centerX,
            int centerZ,
            int startChunkX,
            int startChunkZ,
            long initialCompletedChunks,
            int initialFailedChunks,
            long totalChunks,
            Consumer<WorldPreGenerator.CompletionResult> onCompletion
    ) {
        this.world = world;
        this.worldId = world.getUID();
        this.radius = radius;
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.chunks = new ChunkIterator(centerX, centerZ, radius, startChunkX, startChunkZ);
        this.completedChunks = new AtomicLong(initialCompletedChunks);
        this.failedChunks = new AtomicInteger(initialFailedChunks);
        this.totalChunks = totalChunks > 0 ? totalChunks : ChunkIterator.countTotalChunks(centerX, centerZ, radius);
        this.onCompletion = onCompletion;
        this.sessionStartTime = System.currentTimeMillis();
        this.sessionStartCompletedChunks = initialCompletedChunks;
    }

    public static String formatEta(long etaMillis) {
        if (etaMillis <= 0) {
            return "0s";
        }
        long totalSeconds = (etaMillis + 999) / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;

        StringBuilder sb = new StringBuilder();
        if (hours > 0) {
            sb.append(hours).append("h ");
        }
        if (minutes > 0 || hours > 0) {
            sb.append(minutes).append("m ");
        }
        sb.append(seconds).append("s");
        return sb.toString();
    }

    public UUID getWorldId() {
        return worldId;
    }

    public World getWorld() {
        return world;
    }

    public long getCompletedChunks() {
        return completedChunks.get();
    }

    public long getTotalChunks() {
        return totalChunks;
    }

    public int getFailedChunks() {
        return failedChunks.get();
    }

    public String calculateEta(long chunksLeft) {
        if (chunksLeft <= 0) {
            return "0s";
        }
        long elapsedMillis = System.currentTimeMillis() - sessionStartTime;
        long chunksGeneratedInSession = completedChunks.get() - sessionStartCompletedChunks;

        if (chunksGeneratedInSession <= 0 || elapsedMillis < 1000) {
            return "N/A";
        }

        double chunksPerMilli = (double) chunksGeneratedInSession / elapsedMillis;
        long etaMillis = (long) Math.ceil(chunksLeft / chunksPerMilli);
        return formatEta(etaMillis);
    }

    public void printStatus() {
        if (completed.get()) {
            return;
        }
        long generated = completedChunks.get();
        long left = Math.max(0, totalChunks - generated);
        String eta = calculateEta(left);
        FancyWorldsPlugin.get().getFancyLogger().info("Pre-generating world %s: %d chunks generated, %d left, ETA: %s".formatted(
                world.getName(),
                generated,
                left,
                eta
        ));
    }

    public PreGenData toData(boolean paused) {
        return new PreGenData(
                worldId,
                world.getName(),
                radius,
                centerX,
                centerZ,
                chunks.getCurrentChunkX(),
                chunks.getCurrentChunkZ(),
                completedChunks.get(),
                failedChunks.get(),
                totalChunks,
                paused
        );
    }

    public PreGenData toData() {
        return toData(false);
    }

    public void start() {
        scheduleNextBatch();
    }

    public void scheduleNextBatch() {
        if (completed.get() || !nextBatchScheduled.compareAndSet(false, true)) {
            return;
        }

        FancyWorldsPlugin.get().getServer().getGlobalRegionScheduler().run(FancyWorldsPlugin.get(), task -> {
            nextBatchScheduled.set(false);
            requestNextBatch();
        });
    }

    public void requestNextBatch() {
        if (completed.get()) {
            return;
        }

        if (!FancyWorldsPlugin.get().isEnabled()) {
            finish(true, false);
            return;
        }

        if (Bukkit.getWorld(worldId) != world) {
            finish(true, true);
            return;
        }

        int requestsThisBatch = 0;
        while (requestsThisBatch < MAX_CONCURRENT_CHUNK_REQUESTS && inFlight.get() < MAX_CONCURRENT_CHUNK_REQUESTS) {
            WorldPreGenerator.ChunkCoordinate chunk = chunks.next();
            if (chunk == null) {
                break;
            }

            requestsThisBatch++;
            inFlight.incrementAndGet();
            try {
                world.getChunkAtAsync(chunk.x(), chunk.z(), true).whenComplete((loadedChunk, error) -> {
                    if (error == null) {
                        completedChunks.incrementAndGet();
                    } else {
                        failedChunks.incrementAndGet();
                        FancyWorldsPlugin.get().getFancyLogger().warn("Failed to pre-generate chunk %d, %d in world %s: %s"
                                .formatted(chunk.x(), chunk.z(), world.getName(), error.getMessage()));
                    }

                    inFlight.decrementAndGet();
                    scheduleNextBatch();
                });
            } catch (Throwable error) {
                inFlight.decrementAndGet();
                failedChunks.incrementAndGet();
                FancyWorldsPlugin.get().getFancyLogger().warn("Failed to request chunk %d, %d in world %s for pre-generation: %s"
                        .formatted(chunk.x(), chunk.z(), world.getName(), error.getMessage()));
                scheduleNextBatch();
                break;
            }
        }

        if (inFlight.get() == 0 && !chunks.hasNext()) {
            finish(false, true);
        }
    }

    public void cancelSilently() {
        finish(true, false);
    }

    public void finish(boolean cancelled, boolean notify) {
        if (!completed.compareAndSet(false, true)) {
            return;
        }

        FancyWorldsPlugin.get().getWorldPreGenerator().getJobs().remove(worldId, this);
        if (!cancelled) {
            FancyWorldsPlugin.get().getWorldPreGenerator().getStorage().delete(worldId);
        }
        FancyWorldsPlugin.get().getWorldPreGenerator().stopTickerIfEmpty();
        if (notify && onCompletion != null) {
            onCompletion.accept(new WorldPreGenerator.CompletionResult(completedChunks.get(), failedChunks.get(), cancelled));
        }
    }
}