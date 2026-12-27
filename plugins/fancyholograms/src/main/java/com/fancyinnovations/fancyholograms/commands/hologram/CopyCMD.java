package com.fancyinnovations.fancyholograms.commands.hologram;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.events.HologramCreateEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public final class CopyCMD extends FancyContext {

    public static final CopyCMD INSTANCE = new CopyCMD(FancyHologramsPlugin.get().getRegistry());

    private final HologramRegistryImpl registry;

    public CopyCMD(HologramRegistryImpl registry) {
        this.registry = registry;
    }

    @Command("hologram copy <hologram> <name>")
    @Description("Copies a hologram")
    @CommandPermission("fancyholograms.commands.hologram.copy")
    public void copy(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull String name
    ) {
        if (registry.contains(name)) {
            translator.translate("commands.hologram.create.already_exists")
                    .withPrefix()
                    .replace("name", name)
                    .send(actor.sender());
            return;
        }

        if (name.contains(".")) {
            translator.translate("commands.hologram.create.no_dot")
                    .withPrefix()
                    .send(actor.sender());
            return;
        }

        Player player = actor.requirePlayer();

        final HologramData data = hologram.getData().copy(name);
        Location originalLocation = data.getLocation();
        Location location = player.getLocation();
        location.setPitch(originalLocation.getPitch());
        location.setYaw(originalLocation.getYaw());
        data.setLocation(location);
        data.setFilePath(name);

        final Hologram copy = registry.create(data);
        copy.getData().setHasChanges(true);

        if (!new HologramCreateEvent(copy, player).callEvent()) {
            translator.translate("commands.hologram.create.canceled")
                    .withPrefix()
                    .send(actor.sender());
            return;
        }

        if (!registry.register(copy)) {
            translator.translate("commands.hologram.create.already_exists")
                    .withPrefix()
                    .replace("name", name)
                    .send(actor.sender());
            return;
        }
        registry.saveOnChange(copy.getData());

        translator.translate("commands.hologram.copy.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("name", name)
                .send(actor.sender());
    }
}
