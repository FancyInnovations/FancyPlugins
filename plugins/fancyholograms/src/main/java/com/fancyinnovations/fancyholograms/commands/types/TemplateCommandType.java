package com.fancyinnovations.fancyholograms.commands.types;

import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.template.HologramTemplate;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.autocomplete.SuggestionProvider;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.exception.InvalidValueException;
import revxrsal.commands.node.ExecutionContext;
import revxrsal.commands.parameter.ParameterType;
import revxrsal.commands.stream.MutableStringStream;

public class TemplateCommandType implements ParameterType<BukkitCommandActor, HologramTemplate> {

    public static final TemplateCommandType INSTANCE = new TemplateCommandType();

    private TemplateCommandType() {
    }

    @Override
    public HologramTemplate parse(@NotNull MutableStringStream input, @NotNull ExecutionContext<@NotNull BukkitCommandActor> context) {
        String id = input.readString();

        return FancyHologramsPlugin.get().getTemplateService().get(id)
                .orElseThrow(() -> new InvalidTemplateException(id));
    }

    @Override
    public @NotNull SuggestionProvider<@NotNull BukkitCommandActor> defaultSuggestions() {
        return (ctx) -> FancyHologramsPlugin.get().getTemplateService().getAll().stream()
                .map(HologramTemplate::getId)
                .toList();
    }

    public static class InvalidTemplateException extends InvalidValueException {
        public InvalidTemplateException(@NotNull String input) {
            super(input);
        }
    }

}
