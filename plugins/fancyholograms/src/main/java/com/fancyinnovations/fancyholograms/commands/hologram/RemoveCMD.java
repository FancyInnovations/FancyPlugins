package com.fancyinnovations.fancyholograms.commands.hologram;

import com.fancyinnovations.fancyholograms.api.HologramRegistry;
import com.fancyinnovations.fancyholograms.api.events.HologramDeleteEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

import java.util.concurrent.ExecutorService;

public final class RemoveCMD extends FancyContext {

    public static final RemoveCMD INSTANCE = new RemoveCMD(
            FancyHologramsPlugin.get().getRegistry(),
            FancyHologramsPlugin.get().getHologramThread()
    );

    private final HologramRegistry registry;
    private final ExecutorService executor;

    public RemoveCMD(HologramRegistry registry, ExecutorService executor) {
        this.registry = registry;
        this.executor = executor;
    }

    @Command("hologram remove <hologram>")
    @Description("Removes a hologram")
    @CommandPermission("fancyholograms.commands.hologram.remove")
    public void remove(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram
    ) {
        if (!new HologramDeleteEvent(hologram, actor.sender()).callEvent()) {
            translator.translate("commands.hologram.remove.cancelled")
                    .withPrefix()
                    .send(actor.sender());
            return;
        }

        executor.submit(() -> {
            String message = registry.unregister(hologram)
                    ? "commands.hologram.remove.success"
                    : "commands.hologram.remove.failed";
            translator.translate(message)
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .send(actor.sender());
        });
    }
}
