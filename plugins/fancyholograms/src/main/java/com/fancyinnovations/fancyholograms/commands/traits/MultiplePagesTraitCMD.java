package com.fancyinnovations.fancyholograms.commands.traits;

import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.commands.conditions.HasHologramTrait;
import com.fancyinnovations.fancyholograms.commands.types.DurationCommandType;
import com.fancyinnovations.fancyholograms.commands.types.HologramTextCommandType;
import com.fancyinnovations.fancyholograms.trait.builtin.MultiplePagesTrait;
import de.oliver.fancylib.duration.FancyDuration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.annotation.ParseWith;
import revxrsal.commands.annotation.Range;
import revxrsal.commands.annotation.Suggest;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

import java.util.ArrayList;
import java.util.List;

public final class MultiplePagesTraitCMD extends FancyContext {

    public static final MultiplePagesTraitCMD INSTANCE = new MultiplePagesTraitCMD();

    private MultiplePagesTraitCMD() {
    }

    @Command("hologramtrait multiple_pages <hologram> info")
    @Description("Displays information about the multiple pages trait for the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.multiple_pages.info")
    @HasHologramTrait(MultiplePagesTrait.class)
    public void info(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram
    ) {
        final MultiplePagesTrait trait = hologram.getData().getTraitTrait().getTrait(MultiplePagesTrait.class);
        assert trait != null;

        translator.translate("commands.hologramtrait.multiple_pages.info.header")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .send(actor.sender());

        translator.translate("commands.hologramtrait.multiple_pages.info.mode")
                .replace("mode", trait.getMode().name())
                .send(actor.sender());

        translator.translate("commands.hologramtrait.multiple_pages.info.delay")
                .replace("delay", new FancyDuration(trait.getCycleDelay()).toString())
                .send(actor.sender());

        translator.translate("commands.hologramtrait.multiple_pages.info.current_index")
                .replace("index", String.valueOf(trait.getCurrentPageIndex() + 1))
                .send(actor.sender());

        List<MultiplePagesTrait.Page> pages = trait.getPages();
        StringBuilder preview = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) {
            String lines = String.join("\n", pages.get(i).lines());
            preview.append("<hover:show_text:'")
                    .append(lines)
                    .append("'>[")
                    .append(i + 1)
                    .append("]</hover> ");
        }

        translator.translate("commands.hologramtrait.multiple_pages.info.pages")
                .replace("pages", preview.toString())
                .send(actor.sender());
    }

    @Command("hologramtrait multiple_pages <hologram> mode <mode>")
    @Description("Sets the mode of the multiple pages trait for the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.multiple_pages.mode")
    @HasHologramTrait(MultiplePagesTrait.class)
    public void mode(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull MultiplePagesTrait.Mode mode
    ) {
        final MultiplePagesTrait trait = hologram.getData().getTraitTrait().getTrait(MultiplePagesTrait.class);
        assert trait != null;

        trait.setMode(mode);

        translator.translate("commands.hologramtrait.multiple_pages.mode.updated")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("mode", mode.name())
                .send(actor.sender());
    }

    @Command("hologramtrait multiple_pages <hologram> delay <delay>")
    @Description("Sets the delay between page cycles for the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.multiple_pages.delay")
    @HasHologramTrait(MultiplePagesTrait.class)
    public void delay(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @Suggest({"100ms", "500ms", "1s", "5s", "10s", "30s", "1m"}) FancyDuration delay
    ) {
        final MultiplePagesTrait trait = hologram.getData().getTraitTrait().getTrait(MultiplePagesTrait.class);
        assert trait != null;

        long millis = delay.millis();
        if (delay.isNever()) {
            throw new DurationCommandType.InvalidTimeException(millis == -1 ? "off" : millis + "ms");
        }

        trait.setCycleDelay(millis);

        translator.translate("commands.hologramtrait.multiple_pages.delay.updated")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("delay", delay.toString())
                .send(actor.sender());
    }

    @Command("hologramtrait multiple_pages <hologram> current_index <index>")
    @Description("Sets the current index of the page for the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.multiple_pages.current_index")
    @HasHologramTrait(MultiplePagesTrait.class)
    public void currentIndex(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @Range(min = 1) int index
    ) {
        final MultiplePagesTrait trait = hologram.getData().getTraitTrait().getTrait(MultiplePagesTrait.class);
        assert trait != null;

        if (index < 1 || index > trait.getPages().size()) {
            translator.translate("commands.hologramtrait.multiple_pages.current_index.invalid_index")
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .replace("index", String.valueOf(index))
                    .replace("min", "1")
                    .replace("max", String.valueOf(trait.getPages().size()))
                    .send(actor.sender());
            return;
        }

        trait.setCurrentPageIndex(index - 1); // Adjusting for 0-based index

        translator.translate("commands.hologramtrait.multiple_pages.current_index.updated")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("index", String.valueOf(index))
                .send(actor.sender());
    }

    @Command("hologramtrait multiple_pages <hologram> add_line <page> <text>")
    @Description("Adds a line to the specified page of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.multiple_pages.add_line")
    @HasHologramTrait(MultiplePagesTrait.class)
    public void addLine(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @Range(min = 1) int page,
            final @NotNull @ParseWith(HologramTextCommandType.class) String text
    ) {
        final MultiplePagesTrait trait = hologram.getData().getTraitTrait().getTrait(MultiplePagesTrait.class);
        assert trait != null;

        List<String> newLines = copyPageLines(actor, hologram, trait, page);
        if (newLines == null) {
            return;
        }

        newLines.add(text);

        trait.setLines(page - 1, newLines);

        translator.translate("commands.hologramtrait.multiple_pages.add_line.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("page", String.valueOf(page))
                .send(actor.sender());
    }

    @Command("hologramtrait multiple_pages <hologram> remove_line <page> <index>")
    @Description("Removes a line from the specified page of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.multiple_pages.remove_line")
    @HasHologramTrait(MultiplePagesTrait.class)
    public void removeLine(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @Range(min = 1) int page,
            final @Range(min = 1) int index
    ) {
        final MultiplePagesTrait trait = hologram.getData().getTraitTrait().getTrait(MultiplePagesTrait.class);
        assert trait != null;

        List<String> newLines = copyPageLines(actor, hologram, trait, page);
        if (newLines == null) {
            return;
        }

        if (index < 1 || index > newLines.size()) {
            translator.translate("commands.hologramtrait.multiple_pages.line_not_found")
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .replace("page", String.valueOf(page))
                    .replace("line", String.valueOf(index))
                    .replace("index", String.valueOf(index))
                    .send(actor.sender());
            return;
        }

        newLines.remove(index - 1);
        trait.setLines(page - 1, newLines);

        translator.translate("commands.hologramtrait.multiple_pages.remove_line.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("page", String.valueOf(page))
                .replace("index", String.valueOf(index))
                .send(actor.sender());
    }

    @Command("hologramtrait multiple_pages <hologram> set_line <page> <index> <text>")
    @Description("Sets the text of a line on the specified page of the hologram")
    @CommandPermission("fancyholograms.commands.hologramtrait.multiple_pages.set_line")
    @HasHologramTrait(MultiplePagesTrait.class)
    public void setLine(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @Range(min = 1) int page,
            final @Range(min = 1) int index,
            final @NotNull @ParseWith(HologramTextCommandType.class) String text
    ) {
        final MultiplePagesTrait trait = hologram.getData().getTraitTrait().getTrait(MultiplePagesTrait.class);
        assert trait != null;

        List<String> newLines = copyPageLines(actor, hologram, trait, page);
        if (newLines == null) {
            return;
        }

        if (index < 1 || index > newLines.size()) {
            translator.translate("commands.hologramtrait.multiple_pages.line_not_found")
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .replace("page", String.valueOf(page))
                    .replace("line", String.valueOf(index))
                    .replace("index", String.valueOf(index))
                    .send(actor.sender());
            return;
        }

        newLines.set(index - 1, text);
        trait.setLines(page - 1, newLines);

        translator.translate("commands.hologramtrait.multiple_pages.set_line.success")
                .withPrefix()
                .replace("hologram", hologram.getData().getName())
                .replace("page", String.valueOf(page))
                .replace("line", String.valueOf(index))
                .replace("index", String.valueOf(index))
                .send(actor.sender());
    }

    private @Nullable List<String> copyPageLines(BukkitCommandActor actor, Hologram hologram, MultiplePagesTrait trait, int page) {
        List<MultiplePagesTrait.Page> pages = trait.getPages();
        if (page < 1 || page > pages.size() || pages.get(page - 1) == null) {
            translator.translate("commands.hologramtrait.multiple_pages.page_not_found")
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .replace("page", String.valueOf(page))
                    .replace("index", String.valueOf(page))
                    .send(actor.sender());
            return null;
        }
        return new ArrayList<>(pages.get(page - 1).lines());
    }
}
