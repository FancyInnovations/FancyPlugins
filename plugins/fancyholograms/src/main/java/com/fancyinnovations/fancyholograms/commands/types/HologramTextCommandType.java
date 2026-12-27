package com.fancyinnovations.fancyholograms.commands.types;

import org.jetbrains.annotations.NotNull;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.exception.InputParseException;
import revxrsal.commands.node.ExecutionContext;
import revxrsal.commands.parameter.ParameterType;
import revxrsal.commands.stream.MutableStringStream;

public final class HologramTextCommandType implements ParameterType<BukkitCommandActor, String> {

    @Override
    public String parse(@NotNull MutableStringStream input, @NotNull ExecutionContext<BukkitCommandActor> context) {
        if (input.peek() == '"') {
            MutableStringStream quoted = input.toMutableCopy();
            try {
                String text = quoted.readString();
                quoted.skipWhitespace();
                if (quoted.hasFinished()) {
                    input.skipToEnd();
                    return text;
                }
            } catch (InputParseException ignored) {
                // Unmatched quotes and backslashes can be part of the display text.
            }
        }
        return input.consumeRemaining();
    }

    @Override
    public boolean isGreedy() {
        return true;
    }
}
