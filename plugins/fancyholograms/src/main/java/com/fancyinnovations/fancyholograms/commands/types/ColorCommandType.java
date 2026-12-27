package com.fancyinnovations.fancyholograms.commands.types;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.autocomplete.SuggestionProvider;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.exception.InvalidValueException;
import revxrsal.commands.node.ExecutionContext;
import revxrsal.commands.parameter.ParameterType;
import revxrsal.commands.stream.MutableStringStream;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

public class ColorCommandType implements ParameterType<BukkitCommandActor, Color> {

    public static final ColorCommandType INSTANCE = new ColorCommandType();

    public static final String TRANSPARENT_SUGGESTION = "transparent";
    public static final Color TRANSPARENT_COLOR = Color.fromARGB(0);
    public static final String DEFAULT_SUGGESTION = "default";

    private ColorCommandType() {
    }

    public static String toString(Color color) {
        if (color == null) {
            return DEFAULT_SUGGESTION;
        }

        if (color.asARGB() == TRANSPARENT_COLOR.asARGB()) {
            return TRANSPARENT_SUGGESTION;
        }

        for (NamedTextColor named : NamedTextColor.NAMES.values()) {
            if (color.equals(Color.fromARGB(named.value() | 0xC8000000))) {
                return named.toString().toLowerCase(Locale.ROOT);
            }
        }
        return String.format("#%08X", color.asARGB());
    }

    @Override
    public boolean isGreedy() {
        // Brigadier's single-string argument rejects unquoted hex colors starting with '#'
        return true;
    }

    @Override
    public Color parse(@NotNull MutableStringStream input, @NotNull ExecutionContext<@NotNull BukkitCommandActor> context) {
        String inputStr = input.readString();
        input.skipWhitespace();
        if (input.hasRemaining()) {
            throw new InvalidColorException(inputStr);
        }

        if (inputStr.equalsIgnoreCase(DEFAULT_SUGGESTION)) {
            return null;
        }

        if (inputStr.equalsIgnoreCase(TRANSPARENT_SUGGESTION)) {
            return TRANSPARENT_COLOR;
        }

        if (inputStr.startsWith("#")) {
            if (inputStr.length() != 7 && inputStr.length() != 9) {
                throw new InvalidColorException(inputStr);
            }
            try {
                int value = HexFormat.fromHexDigits(inputStr, 1, inputStr.length());
                return inputStr.length() == 7 ? Color.fromRGB(value) : Color.fromARGB(value);
            } catch (IllegalArgumentException e) {
                throw new InvalidColorException(inputStr);
            }
        }

        NamedTextColor named = NamedTextColor.NAMES.value(inputStr.toLowerCase(Locale.ROOT).replace(' ', '_'));
        if (named == null) {
            throw new InvalidColorException(inputStr);
        }
        return Color.fromARGB(named.value() | 0xC8000000);
    }

    @Override
    public @NotNull SuggestionProvider<@NotNull BukkitCommandActor> defaultSuggestions() {
        return (ctx) -> {
            List<String> suggestions = new ArrayList<>();
            for (NamedTextColor color : NamedTextColor.NAMES.values()) {
                suggestions.add(color.toString().toLowerCase(Locale.ROOT));
            }
            suggestions.add(DEFAULT_SUGGESTION);
            suggestions.add(TRANSPARENT_SUGGESTION);
            return suggestions;
        };
    }

    public static class InvalidColorException extends InvalidValueException {
        public InvalidColorException(@NotNull String input) {
            super(input);
        }
    }
}
