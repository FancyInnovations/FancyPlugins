package com.fancyinnovations.fancyholograms.commands.suggestions;

import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.util.Formats;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import revxrsal.commands.autocomplete.SuggestionProvider;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.exception.InputParseException;
import revxrsal.commands.node.ExecutionContext;
import revxrsal.commands.stream.MutableStringStream;
import revxrsal.commands.stream.StringStream;

import java.util.Collection;
import java.util.List;

public final class HologramCoordinatesSuggestion implements SuggestionProvider<BukkitCommandActor> {

    @Override
    public @NotNull Collection<String> getSuggestions(@NotNull ExecutionContext<BukkitCommandActor> context) {
        MutableStringStream input = StringStream.createMutable(context.input().source());
        for (int i = 1; i < context.command().size(); i++) {
            input.readString();
            input.skipWhitespace();
        }

        int start = input.position();
        int end = start;
        int index = 0;
        while (input.hasRemaining()) {
            try {
                input.readString();
            } catch (InputParseException incomplete) {
                break;
            }
            if (input.hasFinished() || input.peek() != ' ') {
                break;
            }
            if (++index == 5) {
                return List.of();
            }
            input.skipWhitespace();
            end = input.position();
        }
        String prefix = input.source().substring(start, end);

        Hologram hologram = context.getResolvedArgumentOrNull(Hologram.class);
        Location location = hologram == null ? null : hologram.getData().getLocation();
        if (location == null) {
            return List.of(prefix + "~", prefix + "~~");
        }

        double value = switch (index) {
            case 0 -> location.x();
            case 1 -> location.y();
            case 2 -> location.z();
            case 3 -> location.getYaw() + 180f;
            default -> location.getPitch();
        };
        return List.of(prefix + Formats.COORDINATES_DECIMAL.format(value), prefix + "~", prefix + "~~");
    }
}
