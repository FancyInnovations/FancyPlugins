package com.fancyinnovations.fancyholograms.commands.hologram.edit;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.events.HologramUpdateEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.commands.HologramModification;
import com.fancyinnovations.fancyholograms.commands.conditions.IsHologramType;
import com.fancyinnovations.fancyholograms.commands.suggestions.SwapLinesSuggestion;
import com.fancyinnovations.fancyholograms.commands.types.HologramTextCommandType;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.annotation.ParseWith;
import revxrsal.commands.annotation.SuggestWith;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

import java.util.ArrayList;

public final class AddLineAfterCMD extends FancyContext {

    public static final AddLineAfterCMD INSTANCE = new AddLineAfterCMD();

    private AddLineAfterCMD() {
    }

    @IsHologramType(types = {HologramType.TEXT})
    @Command("hologram edit <hologram> add_line_after <line> <text>")
    @Description("Adds a line after a specific line in the hologram")
    @CommandPermission("fancyholograms.commands.hologram.edit.add_line_after")
    public void addLineAfter(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @SuggestWith(SwapLinesSuggestion.class) int line,
            final @NotNull @ParseWith(HologramTextCommandType.class) String text
    ) {
        TextHologramData textData = (TextHologramData) hologram.getData();

        if (line < 1 || line > textData.getText().size()) {
            translator.translate("commands.hologram.edit.lines.line_number_out_of_bounds")
                    .withPrefix()
                    .replace("line", String.valueOf(line))
                    .replace("min", "1")
                    .replace("max", String.valueOf(textData.getText().size()))
                    .send(actor.sender());
            return;
        }

        final ArrayList<String> lines = new ArrayList<>(textData.getText());
        lines.add(line, text);

        final TextHologramData copied = textData.copy(textData.getName());
        copied.setText(lines);

        if (!HologramModification.callModificationEvent(hologram, actor.sender(), copied, HologramUpdateEvent.HologramModification.TEXT)) {
            return;
        }

        textData.setText(lines);

        if (config.isSaveOnChangedEnabled()) {
            plugin.getStorage().save(hologram.getData());
        }

        translator.translate("commands.hologram.edit.lines.inserted")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("line", String.valueOf(line + 1))
                .send(actor.sender());
    }
}
