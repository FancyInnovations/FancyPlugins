package com.fancyinnovations.fancyholograms.commands.traits;

import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.commands.conditions.HasHologramTrait;
import com.fancyinnovations.fancyholograms.commands.types.DurationCommandType;
import com.fancyinnovations.fancyholograms.trait.builtin.FileContentTrait;
import de.oliver.fancylib.duration.FancyDuration;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;
import revxrsal.commands.exception.CommandErrorException;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

public class FileContentTraitCMD extends FancyContext {

    public static final FileContentTraitCMD INSTANCE = new FileContentTraitCMD();

    private FileContentTraitCMD() {

    }

    private static String formatInterval(FancyDuration interval) {
        return interval.isNever() ? "off" : interval.toString();
    }

    private static void requireReadableFile(String filePath) {
        try {
            Path path = Path.of(filePath);
            if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
                throw new CommandErrorException("Choose a readable text file for this hologram.");
            }
        } catch (InvalidPathException e) {
            throw new CommandErrorException("Invalid file path.");
        }
    }

    @Command("hologramtrait file_content <hologram> info")
    @Description("Displays information about the file content trait for the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.file_content.info")
    @HasHologramTrait(FileContentTrait.class)
    public void info(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram
    ) {
        final FileContentTrait trait = hologram.getData().getTraitTrait().getTrait(FileContentTrait.class);
        assert trait != null;

        FileContentTrait.Configuration configuration = trait.getConfig();
        FancyDuration refreshInterval = new FancyDuration(configuration.refreshInterval());

        translator.translate("commands.hologramtrait.file_content.info.header")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .send(actor.sender());

        translator.translate("commands.hologramtrait.file_content.info.file_path")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("file_path", configuration.filePath().isBlank() ? "-" : configuration.filePath())
                .send(actor.sender());

        translator.translate("commands.hologramtrait.file_content.info.refresh_interval")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("refresh_interval", formatInterval(refreshInterval))
                .send(actor.sender());
    }

    @Command("hologramtrait file_content <hologram> file_path <file_path>")
    @Description("Sets the file path for the file content trait of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.file_content.file_path")
    @HasHologramTrait(FileContentTrait.class)
    public void setFilePath(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull String file_path
    ) {
        final FileContentTrait trait = hologram.getData().getTraitTrait().getTrait(FileContentTrait.class);
        assert trait != null;

        requireReadableFile(file_path);
        trait.setFilePath(file_path);

        translator.translate("commands.hologramtrait.file_content.file_path.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("file_path", file_path)
                .send(actor.sender());
    }

    @Command("hologramtrait file_content <hologram> refresh_interval <refresh_interval>")
    @Description("Sets the refresh interval for the file content trait of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.file_content.refresh_interval")
    @HasHologramTrait(FileContentTrait.class)
    public void setRefreshInterval(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final FancyDuration refresh_interval
    ) {
        final FileContentTrait trait = hologram.getData().getTraitTrait().getTrait(FileContentTrait.class);
        assert trait != null;

        long millis = refresh_interval.millis();
        if (millis < -1) {
            throw new DurationCommandType.InvalidTimeException(millis + "ms");
        }

        trait.setRefreshInterval(millis);

        translator.translate("commands.hologramtrait.file_content.refresh_interval.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("refresh_interval", formatInterval(refresh_interval))
                .send(actor.sender());
    }

    @Command("hologramtrait file_content <hologram> update")
    @Description("Updates the file content for the file content trait of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.file_content.update")
    @HasHologramTrait(FileContentTrait.class)
    public void update(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram
    ) {
        final FileContentTrait trait = hologram.getData().getTraitTrait().getTrait(FileContentTrait.class);
        assert trait != null;

        requireReadableFile(trait.getConfig().filePath());
        trait.updateHologram();

        translator.translate("commands.hologramtrait.file_content.update.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .send(actor.sender());
    }
}
