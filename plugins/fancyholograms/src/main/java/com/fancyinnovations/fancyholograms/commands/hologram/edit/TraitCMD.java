package com.fancyinnovations.fancyholograms.commands.hologram.edit;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.trait.HologramTrait;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitRegistry;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitTrait;
import com.fancyinnovations.fancyholograms.commands.FancyContext;
import com.fancyinnovations.fancyholograms.commands.suggestions.AttachedTraitsSuggestion;
import com.fancyinnovations.fancyholograms.commands.suggestions.DetachedTraitsSuggestion;
import de.oliver.fancyanalytics.logger.properties.ThrowableProperty;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.annotation.Command;
import revxrsal.commands.annotation.Description;
import revxrsal.commands.annotation.SuggestWith;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.annotation.CommandPermission;

public final class TraitCMD extends FancyContext {

    public static final TraitCMD INSTANCE = new TraitCMD();

    private TraitCMD() {
    }

    @Command("hologram edit <hologram> trait attach <trait>")
    @Description("Attaches a trait to a hologram")
    @CommandPermission("fancyholograms.commands.hologram.trait.attach")
    public void attach(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @NotNull @SuggestWith(AttachedTraitsSuggestion.class) HologramTraitRegistry.TraitInfo trait
    ) {
        HologramData data = hologram.getData();
        if (data.getTraitTrait().isTraitAttached(trait.clazz())) {
            translator.translate("commands.hologram.edit.trait.attach.already_attached")
                    .withPrefix()
                    .replace("hologram", data.getName())
                    .replace("name", trait.name())
                    .send(actor.sender());
            return;
        }

        try {
            data.addTrait(trait.clazz());
        } catch (RuntimeException | LinkageError e) {
            logger.error("Failed to attach trait " + trait.name(), ThrowableProperty.of(e));
        }

        if (!data.getTraitTrait().isTraitAttached(trait.clazz())) {
            translator.translate("commands.hologram.edit.trait.attach.failed")
                    .withPrefix()
                    .replace("hologram", data.getName())
                    .replace("name", trait.name())
                    .send(actor.sender());
            return;
        }

        saveIfEnabled(data);

        translator.translate("commands.hologram.edit.trait.attach.success")
                .withPrefix()
                .replace("hologram", data.getName())
                .replace("name", trait.name())
                .send(actor.sender());
    }

    @Command("hologram edit <hologram> trait detach <trait>")
    @Description("Detaches a trait from a hologram")
    @CommandPermission("fancyholograms.commands.hologram.trait.detach")
    public void detach(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram,
            final @SuggestWith(DetachedTraitsSuggestion.class) @NotNull HologramTraitRegistry.TraitInfo trait
    ) {
        HologramData data = hologram.getData();
        if (!data.getTraitTrait().isTraitAttached(trait.clazz())) {
            translator.translate("commands.hologram.edit.trait.detach.not_attached")
                    .withPrefix()
                    .replace("hologram", data.getName())
                    .replace("name", trait.name())
                    .send(actor.sender());
            return;
        }

        data.getTraitTrait().removeTrait(trait.clazz());
        saveIfEnabled(data);

        translator.translate("commands.hologram.edit.trait.detach.success")
                .withPrefix()
                .replace("hologram", data.getName())
                .replace("name", trait.name())
                .send(actor.sender());
    }

    @Command("hologram edit <hologram> trait list")
    @Description("Lists all attached traits of a hologram")
    @CommandPermission("fancyholograms.commands.hologram.trait.list")
    public void list(
            final @NotNull BukkitCommandActor actor,
            final @NotNull Hologram hologram
    ) {
        HologramTraitTrait traitTrait = hologram.getData().getTraitTrait();
        if (traitTrait.getTraits().isEmpty()) {
            translator.translate("commands.hologram.edit.trait.list.no_traits")
                    .withPrefix()
                    .replace("hologram", hologram.getData().getName())
                    .send(actor.sender());
            return;
        }

        translator.translate("commands.hologram.edit.trait.list.header")
                .replace("hologram", hologram.getData().getName())
                .withPrefix()
                .send(actor.sender());

        for (HologramTrait trait : traitTrait.getTraits()) {
            translator.translate("commands.hologram.edit.trait.list.entry")
                    .replace("hologram", hologram.getData().getName())
                    .replace("name", trait.getName())
                    .send(actor.sender());
        }
    }

    private void saveIfEnabled(HologramData data) {
        if (config.isSaveOnChangedEnabled() && data.isPersistent()) {
            plugin.getStorage().save(data);
        }
    }
}
