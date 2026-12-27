package com.fancyinnovations.fancyholograms.commands.hologram.edit;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.events.HologramUpdateEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.commands.HologramModification;
import com.fancyinnovations.fancyholograms.commands.suggestions.HologramCoordinatesSuggestion;
import com.fancyinnovations.fancyholograms.util.CoordinateUtils;
import com.fancyinnovations.fancyholograms.util.Formats;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.annotation.SuggestWith;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public final class MoveToCMD extends FancyContext {

    public static final MoveToCMD INSTANCE = new MoveToCMD();

    private MoveToCMD() {
    }

    @Command("hologram edit <hologram> move_to <coordinates>")
    @Description("Teleports the hologram to x y z with optional yaw and pitch")
    @CommandPermission("fancyholograms.commands.hologram.edit.move_to")
    public void moveTo(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull @SuggestWith(HologramCoordinatesSuggestion.class) String[] coordinates
    ) {
        Player player = actor.requirePlayer();

        if (hologram.getData().getLinkedNpcName() != null) {
            translator.translate("commands.hologram.edit.link_with_npc.already_linked")
                    .withPrefix()
                    .send(actor.sender());
            return;
        }

        if (coordinates.length < 3 || coordinates.length > 5) {
            sendInvalidPosition(actor);
            return;
        }

        Location originLocation = hologram.getData().getLocation();
        Location playerLocation = player.getLocation();
        final Double parsedX = CoordinateUtils.calculateCoordinate(coordinates[0], originLocation, playerLocation, Location::x);
        final Double parsedY = CoordinateUtils.calculateCoordinate(coordinates[1], originLocation, playerLocation, Location::y);
        final Double parsedZ = CoordinateUtils.calculateCoordinate(coordinates[2], originLocation, playerLocation, Location::z);

        if (parsedX == null || parsedY == null || parsedZ == null) {
            sendInvalidPosition(actor);
            return;
        }

        final Location location = new Location(
                originLocation != null && originLocation.getWorld() != null ? originLocation.getWorld() : player.getWorld(),
                parsedX, parsedY, parsedZ,
                originLocation != null ? originLocation.getYaw() : 0,
                originLocation != null ? originLocation.getPitch() : 0);

        if (coordinates.length >= 4) {
            final Double parsedYaw = CoordinateUtils.calculateCoordinate(
                    coordinates[3], originLocation, playerLocation, loc -> loc.getYaw() + 180f
            );
            if (parsedYaw == null || !Float.isFinite(parsedYaw.floatValue())) {
                translator.translate("commands.hologram.edit.move_to.invalid_yaw")
                        .withPrefix()
                        .send(actor.sender());
                return;
            }
            location.setYaw(parsedYaw.floatValue() - 180f);
        }

        if (coordinates.length == 5) {
            final Double parsedPitch = CoordinateUtils.calculateCoordinate(
                    coordinates[4], originLocation, playerLocation, Location::getPitch
            );
            if (parsedPitch == null || !Float.isFinite(parsedPitch.floatValue())) {
                translator.translate("commands.hologram.edit.move_to.invalid_pitch")
                        .withPrefix()
                        .send(actor.sender());
                return;
            }
            location.setPitch(parsedPitch.floatValue());
        }

        final HologramData copied = hologram.getData().copy(hologram.getData().getName());
        copied.setLocation(location);

        if (!HologramModification.callModificationEvent(hologram, player, copied, HologramUpdateEvent.HologramModification.POSITION)) {
            return;
        }

        hologram.getData().setLocation(copied.getLocation());

        if (config.isSaveOnChangedEnabled()) {
            plugin.getStorage().save(hologram.getData());
        }

        translator.translate("commands.hologram.edit.position.updated")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("world", location.getWorld() != null ? location.getWorld().getName() : "")
                .replace("x", Formats.COORDINATES_DECIMAL.format(location.x()))
                .replace("y", Formats.COORDINATES_DECIMAL.format(location.y()))
                .replace("z", Formats.COORDINATES_DECIMAL.format(location.z()))
                .send(actor.sender());
    }

    private void sendInvalidPosition(BukkitCommandActor actor) {
        translator.translate("commands.hologram.edit.move_to.invalid_position")
                .withPrefix()
                .send(actor.sender());
    }
}
