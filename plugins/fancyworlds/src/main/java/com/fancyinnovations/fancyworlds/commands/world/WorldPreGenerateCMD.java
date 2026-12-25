package com.fancyinnovations.fancyworlds.commands.world;

import com.fancyinnovations.fancyworlds.api.worlds.FWorld;
import com.fancyinnovations.fancyworlds.pregen.PreGenJob;
import com.fancyinnovations.fancyworlds.pregen.WorldPreGenerator;
import com.fancyinnovations.fancyworlds.utils.FancyContext;
import com.fancyinnovations.fancyworlds.worlds.storage.json.PreGenData;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.annotation.Optional;
import revxrsal.commands.annotation.Range;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

import java.util.Collection;
import java.util.Locale;
import java.util.UUID;

public class WorldPreGenerateCMD extends FancyContext {

    public static final WorldPreGenerateCMD INSTANCE = new WorldPreGenerateCMD();
    private static final int MAXIMUM_RADIUS = 29_999_984;

    @Command({"world pre-generate start", "world pre-generate"})
    @Description("Pre-generates chunks around a world's spawn point")
    @CommandPermission("fancyworlds.commands.world.pre_generate")
    public void preGenerate(
            BukkitCommandActor actor,
            FWorld fworld,
            @Range(min = 1, max = MAXIMUM_RADIUS) int radius
    ) {
        if (!fworld.isWorldLoaded()) {
            translator.translate("commands.world.pre_generate.not_loaded")
                    .withPrefix()
                    .replace("worldName", fworld.getName())
                    .send(actor.sender());
            return;
        }

        start(actor.sender(), fworld.getBukkitWorld(), radius);
    }

    @Command({"world pre-generate info", "world pre-generate status"})
    @Description("Shows information about pre-generation jobs")
    @CommandPermission("fancyworlds.commands.world.pre_generate.info")
    public void info(
            BukkitCommandActor actor,
            @Optional FWorld fworld
    ) {
        WorldPreGenerator preGenerator = plugin.getWorldPreGenerator();
        if (fworld == null) {
            Collection<PreGenData> allTasks = preGenerator.getAllTasks();
            if (allTasks.isEmpty()) {
                translator.translate("commands.world.pre_generate.info.no_jobs")
                        .withPrefix()
                        .send(actor.sender());
                return;
            }

            translator.translate("commands.world.pre_generate.info.list_header")
                    .withPrefix()
                    .replace("jobCount", String.valueOf(allTasks.size()))
                    .send(actor.sender());

            for (PreGenData task : allTasks) {
                boolean running = preGenerator.isRunning(task.worldId(), task.worldName());
                String status = running ? "Running" : "Stopped";
                double percent = task.totalChunks() > 0 ? (task.completedChunks() * 100.0) / task.totalChunks() : 0.0;
                String percentStr = String.format(Locale.ROOT, "%.1f", percent);
                long left = Math.max(0, task.totalChunks() - task.completedChunks());
                PreGenJob job = preGenerator.getRunningJob(task.worldId(), task.worldName());
                String eta = (running && job != null) ? job.calculateEta(left) : "N/A";

                translator.translate("commands.world.pre_generate.info.list_entry")
                        .replace("worldName", task.worldName())
                        .replace("status", status)
                        .replace("completedChunks", String.valueOf(task.completedChunks()))
                        .replace("totalChunks", String.valueOf(task.totalChunks()))
                        .replace("percent", percentStr)
                        .replace("eta", eta)
                        .send(actor.sender());
            }
            return;
        }

        UUID worldId = fworld.getID();
        if (fworld.getBukkitWorld() != null) {
            worldId = fworld.getBukkitWorld().getUID();
        }
        PreGenData task = preGenerator.getJobData(worldId, fworld.getName());
        if (task == null) {
            translator.translate("commands.world.pre_generate.not_found")
                    .withPrefix()
                    .replace("worldName", fworld.getName())
                    .send(actor.sender());
            return;
        }

        boolean running = preGenerator.isRunning(task.worldId(), task.worldName());
        String status = running ? "Running" : "Stopped";
        long remaining = Math.max(0, task.totalChunks() - task.completedChunks());
        double percent = task.totalChunks() > 0 ? (task.completedChunks() * 100.0) / task.totalChunks() : 0.0;
        String percentStr = String.format(Locale.ROOT, "%.1f", percent);
        PreGenJob job = preGenerator.getRunningJob(task.worldId(), task.worldName());
        String eta = (running && job != null) ? job.calculateEta(remaining) : "N/A";

        translator.translate("commands.world.pre_generate.info.detail_header")
                .withPrefix()
                .replace("worldName", task.worldName())
                .send(actor.sender());
        translator.translate("commands.world.pre_generate.info.status")
                .replace("status", status)
                .send(actor.sender());
        translator.translate("commands.world.pre_generate.info.progress")
                .replace("completedChunks", String.valueOf(task.completedChunks()))
                .replace("totalChunks", String.valueOf(task.totalChunks()))
                .replace("percent", percentStr)
                .send(actor.sender());
        translator.translate("commands.world.pre_generate.info.remaining")
                .replace("remainingChunks", String.valueOf(remaining))
                .send(actor.sender());
        translator.translate("commands.world.pre_generate.info.failed")
                .replace("failedChunks", String.valueOf(task.failedChunks()))
                .send(actor.sender());
        translator.translate("commands.world.pre_generate.info.radius")
                .replace("radius", String.valueOf(task.radius()))
                .send(actor.sender());
        translator.translate("commands.world.pre_generate.info.center")
                .replace("centerX", String.valueOf(task.centerX()))
                .replace("centerZ", String.valueOf(task.centerZ()))
                .send(actor.sender());
        translator.translate("commands.world.pre_generate.info.eta")
                .replace("eta", eta)
                .send(actor.sender());
    }

    @Command({"world pre-generate stop", "world pre-generate pause", "world pre-generate cancel"})
    @Description("Stops a running pre-generation job")
    @CommandPermission("fancyworlds.commands.world.pre_generate.stop")
    public void stop(
            BukkitCommandActor actor,
            @Optional FWorld fworld
    ) {
        if (fworld == null) {
            fworld = plugin.getWorldService().getWorldByName(actor.requirePlayer().getWorld().getName());
            if (fworld == null) {
                translator.translate("common.world_not_found")
                        .withPrefix()
                        .replace("worldName", actor.requirePlayer().getWorld().getName())
                        .send(actor.sender());
                return;
            }
        }

        UUID worldId = fworld.getID();
        if (fworld.getBukkitWorld() != null) {
            worldId = fworld.getBukkitWorld().getUID();
        }

        WorldPreGenerator.StopResult result = plugin.getWorldPreGenerator().stop(worldId, fworld.getName());
        switch (result) {
            case STOPPED -> translator.translate("commands.world.pre_generate.stopped")
                    .withPrefix()
                    .replace("worldName", fworld.getName())
                    .send(actor.sender());
            case NOT_RUNNING -> translator.translate("commands.world.pre_generate.not_running")
                    .withPrefix()
                    .replace("worldName", fworld.getName())
                    .send(actor.sender());
            case NOT_FOUND -> translator.translate("commands.world.pre_generate.not_found")
                    .withPrefix()
                    .replace("worldName", fworld.getName())
                    .send(actor.sender());
        }
    }

    @Command({"world pre-generate resume", "world pre-generate continue"})
    @Description("Resumes a stopped pre-generation job")
    @CommandPermission("fancyworlds.commands.world.pre_generate.resume")
    public void resume(
            BukkitCommandActor actor,
            @Optional FWorld fworld
    ) {
        if (fworld == null) {
            fworld = plugin.getWorldService().getWorldByName(actor.requirePlayer().getWorld().getName());
            if (fworld == null) {
                translator.translate("common.world_not_found")
                        .withPrefix()
                        .replace("worldName", actor.requirePlayer().getWorld().getName())
                        .send(actor.sender());
                return;
            }
        }

        if (!fworld.isWorldLoaded()) {
            translator.translate("commands.world.pre_generate.not_loaded")
                    .withPrefix()
                    .replace("worldName", fworld.getName())
                    .send(actor.sender());
            return;
        }

        final FWorld targetWorld = fworld;
        WorldPreGenerator.ResumeResult result = plugin.getWorldPreGenerator().resume(
                fworld.getBukkitWorld(),
                completion -> sendCompletion(actor.sender(), targetWorld.getName(), completion)
        );

        switch (result) {
            case RESUMED -> translator.translate("commands.world.pre_generate.resumed")
                    .withPrefix()
                    .replace("worldName", fworld.getName())
                    .send(actor.sender());
            case ALREADY_RUNNING -> translator.translate("commands.world.pre_generate.already_running")
                    .withPrefix()
                    .replace("worldName", fworld.getName())
                    .send(actor.sender());
            case NOT_FOUND -> translator.translate("commands.world.pre_generate.not_found")
                    .withPrefix()
                    .replace("worldName", fworld.getName())
                    .send(actor.sender());
        }
    }

    @Command({"world pre-generate delete", "world pre-generate remove"})
    @Description("Deletes a pre-generation job")
    @CommandPermission("fancyworlds.commands.world.pre_generate.delete")
    public void delete(
            BukkitCommandActor actor,
            @Optional FWorld fworld
    ) {
        if (fworld == null) {
            fworld = plugin.getWorldService().getWorldByName(actor.requirePlayer().getWorld().getName());
            if (fworld == null) {
                translator.translate("common.world_not_found")
                        .withPrefix()
                        .replace("worldName", actor.requirePlayer().getWorld().getName())
                        .send(actor.sender());
                return;
            }
        }

        UUID worldId = fworld.getID();
        if (fworld.getBukkitWorld() != null) {
            worldId = fworld.getBukkitWorld().getUID();
        }

        WorldPreGenerator.DeleteResult result = plugin.getWorldPreGenerator().delete(worldId, fworld.getName());
        switch (result) {
            case DELETED -> translator.translate("commands.world.pre_generate.deleted")
                    .withPrefix()
                    .replace("worldName", fworld.getName())
                    .send(actor.sender());
            case NOT_FOUND -> translator.translate("commands.world.pre_generate.not_found")
                    .withPrefix()
                    .replace("worldName", fworld.getName())
                    .send(actor.sender());
        }
    }

    public void start(CommandSender sender, World world, int radius) {
        WorldPreGenerator.StartResult result = plugin.getWorldPreGenerator().start(
                world,
                radius,
                completion -> sendCompletion(sender, world.getName(), completion)
        );

        if (result == WorldPreGenerator.StartResult.ALREADY_RUNNING) {
            translator.translate("commands.world.pre_generate.already_running")
                    .withPrefix()
                    .replace("worldName", world.getName())
                    .send(sender);
            return;
        }

        translator.translate("commands.world.pre_generate.started")
                .withPrefix()
                .replace("worldName", world.getName())
                .replace("radius", String.valueOf(radius))
                .send(sender);
    }

    private void sendCompletion(
            CommandSender sender,
            String worldName,
            WorldPreGenerator.CompletionResult completion
    ) {
        if (completion.cancelled()) {
            translator.translate("commands.world.pre_generate.cancelled")
                    .withPrefix()
                    .replace("worldName", worldName)
                    .send(sender);
            return;
        }

        if (completion.failedChunks() > 0) {
            translator.translate("commands.world.pre_generate.completed_with_failures")
                    .withPrefix()
                    .replace("worldName", worldName)
                    .replace("chunkCount", String.valueOf(completion.completedChunks()))
                    .replace("failedChunkCount", String.valueOf(completion.failedChunks()))
                    .send(sender);
            return;
        }

        translator.translate("commands.world.pre_generate.completed")
                .withPrefix()
                .replace("worldName", worldName)
                .replace("chunkCount", String.valueOf(completion.completedChunks()))
                .send(sender);
    }
}
