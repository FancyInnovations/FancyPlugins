package com.fancyinnovations.fancyholograms.commands.hologram.edit;

import com.fancyinnovations.fancyholograms.api.data.DisplayHologramData;
import com.fancyinnovations.fancyholograms.api.events.HologramUpdateEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.commands.HologramModification;
import com.fancyinnovations.fancyholograms.commands.conditions.IsHologramType;
import de.oliver.fancylib.colors.GlowingColor;
import de.oliver.fancylib.translations.message.SimpleMessage;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.annotation.Optional;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

import java.util.Objects;

public final class GlowingCMD extends FancyContext {

    public static final GlowingCMD INSTANCE = new GlowingCMD();

    private GlowingCMD() {
    }

    @IsHologramType(types = {HologramType.ITEM, HologramType.BLOCK})
    @Command("hologram edit <hologram> glowing")
    @Description("Toggle glowing or set a glowing color for item and block holograms")
    @CommandPermission("fancyholograms.commands.hologram.glowing")
    public void glowing(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @Optional GlowingColor color
    ) {
        DisplayHologramData displayData = (DisplayHologramData) hologram.getData();
        GlowingColor newColor = color;
        if (color == null) {
            newColor = displayData.getGlowingColor() == GlowingColor.DISABLED
                    ? GlowingColor.WHITE
                    : GlowingColor.DISABLED;
        }

        final DisplayHologramData copied = displayData.copy(displayData.getName());
        copied.setGlowingColor(newColor);
        if (!HologramModification.callModificationEvent(hologram, actor.sender(), copied, HologramUpdateEvent.HologramModification.GLOWING)) {
            return;
        }

        GlowingColor appliedColor = Objects.requireNonNullElse(copied.getGlowingColor(), GlowingColor.DISABLED);
        displayData.setGlowingColor(appliedColor);
        if (config.isSaveOnChangedEnabled()) {
            plugin.getStorage().save(hologram.getData());
        }

        if (appliedColor == GlowingColor.DISABLED) {
            translator.translate("commands.hologram.edit.glowing.disabled")
                    .withPrefix()
                    .replace("hologram", displayData.getName())
                    .send(actor.sender());
            return;
        }

        String message = color == null ? "commands.hologram.edit.glowing.enabled" : "commands.hologram.edit.glowing.color_set";
        String colorKey = appliedColor.getTranslationKey().replace("color_", "");
        translator.translate(message)
                .withPrefix()
                .replace("hologram", displayData.getName())
                .replace("color", ((SimpleMessage) translator.translate("common.colors." + colorKey)).getMessage())
                .send(actor.sender());
    }
}
