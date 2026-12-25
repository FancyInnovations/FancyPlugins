package com.fancyinnovations.fancyworlds.pregen;

import com.fancyinnovations.fancyworlds.main.FancyWorldsPlugin;
import com.fancyinnovations.fancyworlds.worlds.storage.json.JsonPreGenStorage;
import com.fancyinnovations.fancyworlds.worlds.storage.json.PreGenData;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class WorldPreGenerator {

    public static final int CHUNK_SIZE = 16;
    public static final int MAX_CONCURRENT_CHUNK_REQUESTS = 8;

    private final FancyWorldsPlugin plugin;
    private final JsonPreGenStorage storage;
    private final Map<UUID, PreGenJob> jobs = new ConcurrentHashMap<>();
    private final AtomicReference<ScheduledTask> tickerTask = new AtomicReference<>();

    public WorldPreGenerator(FancyWorldsPlugin plugin) {
        this.plugin = plugin;
        this.storage = new JsonPreGenStorage();
    }

    public StartResult start(
            World world,
            int radius,
            Consumer<CompletionResult> onCompletion
    ) {
        PreGenJob job = new PreGenJob(world, radius, onCompletion);
        PreGenJob existingJob = jobs.putIfAbsent(world.getUID(), job);
        if (existingJob != null) {
            return StartResult.ALREADY_RUNNING;
        }

        storage.save(job.toData(false));
        job.start();
        ensureTickerRunning();
        return StartResult.STARTED;
    }

    public void resumeAll() {
        for (PreGenData task : storage.getAll()) {
            if (task.paused()) {
                continue;
            }
            resumeTask(task);
        }
    }

    public void resume(World world) {
        if (jobs.containsKey(world.getUID())) {
            return;
        }

        PreGenData task = getStoredData(world.getUID(), world.getName());
        if (task == null || task.paused()) {
            return;
        }
        resumeTask(task);
    }

    public ResumeResult resume(World world, Consumer<CompletionResult> onCompletion) {
        if (jobs.containsKey(world.getUID())) {
            return ResumeResult.ALREADY_RUNNING;
        }

        PreGenData task = getStoredData(world.getUID(), world.getName());
        if (task == null) {
            return ResumeResult.NOT_FOUND;
        }

        if (task.totalChunks() > 0 && task.completedChunks() >= task.totalChunks()) {
            storage.delete(task.worldId());
            return ResumeResult.NOT_FOUND;
        }

        Consumer<CompletionResult> callback = onCompletion != null
                ? onCompletion
                : completion -> logResumedCompletion(world.getName(), completion);

        PreGenJob job = new PreGenJob(
                world,
                task.radius(),
                task.centerX(),
                task.centerZ(),
                task.currentChunkX(),
                task.currentChunkZ(),
                task.completedChunks(),
                task.failedChunks(),
                task.totalChunks(),
                callback
        );

        jobs.put(world.getUID(), job);
        storage.save(job.toData(false));
        job.start();
        plugin.getFancyLogger().info("Resumed pre-generation for world %s (%d/%d chunks generated, %d left)...".formatted(
                world.getName(),
                task.completedChunks(),
                task.totalChunks(),
                Math.max(0, task.totalChunks() - task.completedChunks())
        ));
        ensureTickerRunning();
        return ResumeResult.RESUMED;
    }

    public StopResult stop(UUID worldId, String worldName) {
        PreGenJob job = getRunningJob(worldId, worldName);
        if (job != null) {
            storage.save(job.toData(true));
            job.cancelSilently();
            return StopResult.STOPPED;
        }

        PreGenData stored = getStoredData(worldId, worldName);
        if (stored != null) {
            if (!stored.paused()) {
                storage.save(new PreGenData(
                        stored.worldId(),
                        stored.worldName(),
                        stored.radius(),
                        stored.centerX(),
                        stored.centerZ(),
                        stored.currentChunkX(),
                        stored.currentChunkZ(),
                        stored.completedChunks(),
                        stored.failedChunks(),
                        stored.totalChunks(),
                        true
                ));
            }
            return StopResult.NOT_RUNNING;
        }

        return StopResult.NOT_FOUND;
    }

    public DeleteResult delete(UUID worldId, String worldName) {
        PreGenJob job = getRunningJob(worldId, worldName);
        boolean wasRunning = false;
        if (job != null) {
            wasRunning = true;
            jobs.remove(job.getWorldId(), job);
            job.cancelSilently();
            storage.delete(job.getWorldId());
            stopTickerIfEmpty();
        }

        PreGenData stored = getStoredData(worldId, worldName);
        boolean wasInStorage = false;
        if (stored != null) {
            wasInStorage = true;
            storage.delete(stored.worldId());
        }

        if (wasRunning || wasInStorage) {
            return DeleteResult.DELETED;
        }
        return DeleteResult.NOT_FOUND;
    }

    public boolean isRunning(UUID worldId, String worldName) {
        return getRunningJob(worldId, worldName) != null;
    }

    public PreGenJob getRunningJob(UUID worldId, String worldName) {
        if (worldId != null) {
            PreGenJob job = jobs.get(worldId);
            if (job != null) {
                return job;
            }
        }
        if (worldName != null) {
            for (PreGenJob job : jobs.values()) {
                if (job.getWorld().getName().equalsIgnoreCase(worldName)) {
                    return job;
                }
            }
        }
        return null;
    }

    public PreGenData getStoredData(UUID worldId, String worldName) {
        for (PreGenData task : storage.getAll()) {
            if (worldId != null && task.worldId().equals(worldId)) {
                return task;
            }
            if (worldName != null && task.worldName().equalsIgnoreCase(worldName)) {
                return task;
            }
        }
        return null;
    }

    public PreGenData getJobData(UUID worldId, String worldName) {
        PreGenJob job = getRunningJob(worldId, worldName);
        if (job != null) {
            return job.toData(false);
        }
        return getStoredData(worldId, worldName);
    }

    public Map<UUID, PreGenJob> getJobs() {
        return jobs;
    }

    public Collection<PreGenData> getAllTasks() {
        Map<UUID, PreGenData> result = new LinkedHashMap<>();
        for (PreGenData stored : storage.getAll()) {
            result.put(stored.worldId(), stored);
        }
        for (PreGenJob job : jobs.values()) {
            result.put(job.getWorldId(), job.toData(false));
        }
        return result.values();
    }

    private void resumeTask(PreGenData task) {
        World bukkitWorld = Bukkit.getWorld(task.worldId());
        if (bukkitWorld == null) {
            bukkitWorld = Bukkit.getWorld(task.worldName());
        }
        if (bukkitWorld == null) {
            return;
        }
        final World world = bukkitWorld;
        if (jobs.containsKey(world.getUID())) {
            return;
        }

        if (task.totalChunks() > 0 && task.completedChunks() >= task.totalChunks()) {
            storage.delete(task.worldId());
            return;
        }

        PreGenJob job = new PreGenJob(
                world,
                task.radius(),
                task.centerX(),
                task.centerZ(),
                task.currentChunkX(),
                task.currentChunkZ(),
                task.completedChunks(),
                task.failedChunks(),
                task.totalChunks(),
                completion -> logResumedCompletion(world.getName(), completion)
        );

        jobs.put(world.getUID(), job);
        job.start();
        plugin.getFancyLogger().info("Resumed pre-generation for world %s (%d/%d chunks generated, %d left)...".formatted(
                world.getName(),
                task.completedChunks(),
                task.totalChunks(),
                Math.max(0, task.totalChunks() - task.completedChunks())
        ));
        ensureTickerRunning();
    }

    private void logResumedCompletion(String worldName, CompletionResult completion) {
        if (completion.cancelled()) {
            plugin.getFancyLogger().info("Pre-generation for world %s was stopped.".formatted(worldName));
        } else if (completion.failedChunks() > 0) {
            plugin.getFancyLogger().info("Finished pre-generating world %s with %d failed chunk(s). Processed %d chunks.".formatted(
                    worldName,
                    completion.failedChunks(),
                    completion.completedChunks()
            ));
        } else {
            plugin.getFancyLogger().info("Finished pre-generating world %s. Processed %d chunks.".formatted(
                    worldName,
                    completion.completedChunks()
            ));
        }
    }

    public void cancelAll() {
        stopTicker();
        for (PreGenJob job : jobs.values()) {
            job.cancelSilently();
            storage.delete(job.getWorldId());
        }
        jobs.clear();
    }

    public void onDisable() {
        stopTicker();
        for (PreGenJob job : jobs.values()) {
            storage.save(job.toData(false));
            job.cancelSilently();
        }
        jobs.clear();
    }

    private void ensureTickerRunning() {
        if (tickerTask.get() != null) {
            return;
        }
        ScheduledTask task = plugin.getServer().getAsyncScheduler().runAtFixedRate(
                plugin,
                t -> tick(),
                1,
                1,
                TimeUnit.SECONDS
        );
        if (!tickerTask.compareAndSet(null, task)) {
            task.cancel();
        }
    }

    private void stopTicker() {
        ScheduledTask task = tickerTask.getAndSet(null);
        if (task != null) {
            task.cancel();
        }
    }

    public void stopTickerIfEmpty() {
        if (jobs.isEmpty()) {
            stopTicker();
        }
    }

    private void tick() {
        if (jobs.isEmpty()) {
            stopTickerIfEmpty();
            return;
        }
        for (PreGenJob job : jobs.values()) {
            job.printStatus();
            storage.save(job.toData());
        }
    }

    public JsonPreGenStorage getStorage() {
        return storage;
    }

    public enum StartResult {
        STARTED,
        ALREADY_RUNNING
    }

    public enum StopResult {
        STOPPED,
        NOT_RUNNING,
        NOT_FOUND
    }

    public enum ResumeResult {
        RESUMED,
        ALREADY_RUNNING,
        NOT_FOUND
    }

    public enum DeleteResult {
        DELETED,
        NOT_FOUND
    }

    public record CompletionResult(long completedChunks, int failedChunks, boolean cancelled) {
    }

    public record ChunkCoordinate(int x, int z) {
    }

}
