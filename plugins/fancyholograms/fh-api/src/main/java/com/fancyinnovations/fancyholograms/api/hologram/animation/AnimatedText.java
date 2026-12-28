package com.fancyinnovations.fancyholograms.api.hologram.animation;

import de.oliver.fancylib.duration.FancyDuration;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.Context;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.lushplugins.chatcolorhandler.common.parser.ParserType;
import org.lushplugins.chatcolorhandler.paper.PaperColor;
import org.lushplugins.chatcolorhandler.paper.resolver.Resolver;

import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;

@ApiStatus.Internal
public final class AnimatedText {

    private static final Pattern ANIMATION_TAG = Pattern.compile("<animation:", Pattern.CASE_INSENSITIVE);

    private final Map<String, Animation> animations = new HashMap<>();
    private final String markerPrefix = "fancyholograms.animation." + UUID.randomUUID() + ".";
    private final Component text;

    public AnimatedText(String text, @Nullable Player player) {
        this(resolver -> {
            if (Bukkit.isStopping()) {
                return MiniMessage.miniMessage().deserialize(text, resolver);
            }

            return PaperColor.handler().translate(text, player, parsers -> parsers.defaults().parser(new AnimationResolver(resolver)));
        });
    }

    AnimatedText(Function<TagResolver, Component> parser) {
        this.text = parser.apply(TagResolver.resolver("animation", this::parseAnimation));
    }

    public static boolean containsAnimation(String text) {
        return ANIMATION_TAG.matcher(text).find();
    }

    private static long readDuration(ArgumentQueue args, long defaultValue) {
        if (!args.hasNext()) {
            return defaultValue;
        }

        long duration = FancyDuration.parse(args.pop().value()).millis();
        if (duration < 1 || duration > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid animation duration");
        }

        return duration;
    }

    private static TextColor readColor(ArgumentQueue args, TextColor defaultValue) {
        if (!args.hasNext()) {
            return defaultValue;
        }

        String value = args.pop().lowerValue();
        TextColor color = value.startsWith("#")
                ? TextColor.fromHexString(value)
                : NamedTextColor.NAMES.value(value);

        if (color == null) {
            throw new IllegalArgumentException("Invalid animation color: " + value);
        }

        return color;
    }

    private static boolean readDirection(ArgumentQueue args, boolean defaultRight) {
        if (!args.hasNext()) {
            return defaultRight;
        }

        return switch (args.pop().value().toLowerCase(Locale.ROOT)) {
            case "left" -> false;
            case "right" -> true;
            default -> throw new IllegalArgumentException("Animation direction must be left or right");
        };
    }

    public Component render(long elapsed) {
        if (animations.isEmpty()) {
            return text;
        }

        return render(text, elapsed).compact();
    }

    private Component render(Component component, long elapsed) {
        List<Component> children = component.children().stream()
                .map(child -> render(child, elapsed))
                .toList();

        // The resolver marks each animated section with a temporary component
        // Replace the marker with the rendered text before sending it to the player
        if (component instanceof TranslatableComponent translatable) {
            Animation animation = animations.get(translatable.key());
            if (animation != null) {
                Component content = Component.empty().style(component.style()).children(children);
                return animation.render(content, elapsed);
            }

            return translatable.arguments(translatable.arguments().stream()
                    .map(
                            argument -> argument.value() instanceof Component value
                                    ? TranslationArgument.component(render(value, elapsed))
                                    : argument
                    )
                    .toList()
            ).children(children);
        }

        return component.children(children);
    }

    private Tag parseAnimation(ArgumentQueue args, Context context) {
        String preset = args.popOr("Missing animation preset").lowerValue();
        Animation animation;

        try {
            animation = switch (preset) {
                case "rainbow" -> {
                    long duration = readDuration(args, 2000);
                    boolean right = readDirection(args, false);
                    yield (text, elapsed) -> TextAnimations.rainbow(text, elapsed, duration, right);
                }
                case "wave" -> {
                    long duration = readDuration(args, 2000);
                    TextColor base = readColor(args, NamedTextColor.AQUA);
                    TextColor highlight = readColor(args, NamedTextColor.WHITE);
                    boolean right = readDirection(args, true);
                    yield (text, elapsed) -> TextAnimations.wave(text, elapsed, duration, base, highlight, right);
                }
                case "typewriter" -> {
                    long delay = readDuration(args, 100);
                    long hold = readDuration(args, 1500);
                    yield (text, elapsed) -> TextAnimations.typewriter(text, elapsed, delay, hold);
                }
                case "blink" -> {
                    long visible = readDuration(args, 700);
                    long hidden = readDuration(args, 500);
                    yield (text, elapsed) -> TextAnimations.blink(text, elapsed, visible, hidden);
                }
                case "frames" -> parseFrames(args, context);
                default -> throw new IllegalArgumentException("Unknown animation preset: " + preset);
            };

            if (args.hasNext()) {
                throw new IllegalArgumentException("Too many animation arguments");
            }
        } catch (IllegalArgumentException e) {
            throw context.newException(e.getMessage(), e, args);
        }

        String marker = markerPrefix + animations.size();
        animations.put(marker, animation);

        if (preset.equals("frames")) {
            return Tag.selfClosingInserting(Component.translatable(marker));
        }

        return Tag.inserting(Component.translatable(marker));
    }

    private Animation parseFrames(ArgumentQueue args, Context context) {
        List<Frame> frames = new ArrayList<>();
        long totalDuration = 0;

        while (args.hasNext()) {
            long duration = readDuration(args, 2000);
            Component text = context.deserialize(args.popOr("Missing frame text").value());

            frames.add(new Frame(text, duration));
            totalDuration += duration;
        }

        if (frames.isEmpty()) {
            throw new IllegalArgumentException("At least one animation frame is required");
        }

        long duration = totalDuration;
        return (text, elapsed) -> {
            long time = elapsed % duration;
            for (Frame frame : frames) {
                if (time < frame.duration()) {
                    return text.append(render(frame.text(), elapsed));
                }
                time -= frame.duration();
            }

            return text;
        };
    }

    @FunctionalInterface
    private interface Animation {
        Component render(Component text, long elapsed);
    }

    private record Frame(Component text, long duration) {
    }

    private record AnimationResolver(TagResolver resolver) implements Resolver {

        @Override
        public ParserType getType() {
            return ParserType.COLOR;
        }

        @Override
        public TagResolver getResolver(@Nullable Audience audience) {
            return resolver;
        }
    }
}
