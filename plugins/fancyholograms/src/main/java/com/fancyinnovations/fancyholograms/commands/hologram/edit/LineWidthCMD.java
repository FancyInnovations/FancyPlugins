package com.fancyinnovations.fancyholograms.commands.hologram.edit;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.events.HologramUpdateEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.commands.HologramModification;
import com.fancyinnovations.fancyholograms.commands.conditions.IsHologramType;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.annotation.Range;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public final class LineWidthCMD extends FancyContext {

    public static final LineWidthCMD INSTANCE = new LineWidthCMD();

    private LineWidthCMD() {
    }

    @IsHologramType(types = {HologramType.TEXT})
    @Command("hologram edit <hologram> line_width <width>")
    @Description("Sets the maximum text line width in pixels before wrapping")
    @CommandPermission("fancyholograms.commands.hologram.edit.line_width")
    public void set(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @Range(min = 1) int width
    ) {
        TextHologramData textData = (TextHologramData) hologram.getData();

        if (width == textData.getLineWidth()) {
            translator.translate("commands.hologram.edit.line_width.already_set")
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .replace("width", String.valueOf(width))
                    .send(actor.sender());
            return;
        }

        final TextHologramData copied = textData.copy(textData.getName());
        copied.setLineWidth(width);

        if (!HologramModification.callModificationEvent(hologram, actor.sender(), copied, HologramUpdateEvent.HologramModification.LINE_WIDTH)) {
            return;
        }

        textData.setLineWidth(copied.getLineWidth());

        if (config.isSaveOnChangedEnabled()) {
            plugin.getStorage().save(hologram.getData());
        }

        translator.translate("commands.hologram.edit.line_width.updated")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("width", String.valueOf(textData.getLineWidth()))
                .send(actor.sender());
    }
}
