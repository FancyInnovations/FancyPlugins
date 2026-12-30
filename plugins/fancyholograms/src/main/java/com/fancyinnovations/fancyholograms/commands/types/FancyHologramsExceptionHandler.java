package com.fancyinnovations.fancyholograms.commands.types;

import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import com.fancyinnovations.fancyholograms.commands.conditions.HologramTypeCondition;
import de.oliver.fancylib.translations.Translator;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.bukkit.exception.BukkitExceptionHandler;

public final class FancyHologramsExceptionHandler extends BukkitExceptionHandler {

    private final Translator translator;

    public FancyHologramsExceptionHandler(Translator translator) {
        this.translator = translator;
    }

    @HandleException
    public void onInvalidHologram(HologramCommandType.InvalidHologramException e, BukkitCommandActor actor) {
        translator.translate("common.hologram.not_found")
                .withPrefix()
                .replaceStripped("name", e.input())
                .send(actor.sender());
    }

    @HandleException
    public void onInvalidTemplate(TemplateCommandType.InvalidTemplateException e, BukkitCommandActor actor) {
        translator.translate("common.template.not_found")
                .withPrefix()
                .replaceStripped("template", e.input())
                .send(actor.sender());
    }

    @HandleException
    public void onInvalidTrait(TraitCommandType.InvalidTraitException e, BukkitCommandActor actor) {
        translator.translate("commands.hologram.edit.trait.not_found")
                .withPrefix()
                .replaceStripped("name", e.input())
                .send(actor.sender());
    }

    @HandleException
    public void onInvalidTime(DurationCommandType.InvalidTimeException e, BukkitCommandActor actor) {
        translator.translate("common.invalid_duration")
                .withPrefix()
                .replaceStripped("duration", e.input())
                .send(actor.sender());
    }

    @HandleException
    public void onInvalidGlowingColor(GlowingColorCommandType.InvalidGlowingColorException e, BukkitCommandActor actor) {
        translator.translate("commands.hologram.edit.glowing.invalid_color")
                .withPrefix()
                .replaceStripped("color", e.input())
                .send(actor.sender());
    }

    @HandleException
    public void onInvalidBackgroundColor(ColorCommandType.InvalidColorException e, BukkitCommandActor actor) {
        translator.translate("commands.hologram.edit.background.invalid_color")
                .withPrefix()
                .send(actor.sender());
    }

    @HandleException
    public void onInvalidHologramType(HologramTypeCondition.InvalidHologramTypeException e, BukkitCommandActor actor) {
        translator.translate("common.hologram.invalid_type")
                .withPrefix()
                .replace("types", String.join(", ", e.getExpectedTypes().stream().map(HologramType::name).toList()))
                .send(actor.sender());
    }
}
