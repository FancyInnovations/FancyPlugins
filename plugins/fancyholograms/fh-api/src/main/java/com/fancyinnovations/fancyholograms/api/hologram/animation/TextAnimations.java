package com.fancyinnovations.fancyholograms.api.hologram.animation;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.util.HSVLike;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TextAnimations {

    private static final Pattern CHARACTER = Pattern.compile("\\X");

    private TextAnimations() {
    }

    public static Component rainbow(Component text, long elapsed, long duration, boolean right) {
        int length = Math.max(1, countCharacters(text));
        float phase = (float) (elapsed % duration) / duration * (right ? -1 : 1);

        return new CharacterRenderer(Integer.MAX_VALUE, index -> {
            float hue = (float) index / length + phase;
            return TextColor.color(HSVLike.hsvLike(hue - (float) Math.floor(hue), 1, 1));
        }).render(text);
    }

    public static Component wave(Component text, long elapsed, long duration, TextColor base, TextColor highlight, boolean right) {
        int length = Math.max(1, countCharacters(text));
        float phase = (float) (elapsed % duration) / duration;
        float center = (right ? phase : 1 - phase) * (length + 2) - 1;

        return new CharacterRenderer(Integer.MAX_VALUE, index -> {
            float distance = (index - center) / 1.15f;
            float strength = (float) Math.exp(-distance * distance);
            return TextColor.lerp(strength, base, highlight);
        }).render(text);
    }

    public static Component typewriter(Component text, long elapsed, long delay, long hold) {
        int length = countCharacters(text);
        long duration = length * delay + hold + 500;
        long time = elapsed % duration;

        if (time >= length * delay + hold) {
            return new CharacterRenderer(0, null).render(text);
        }

        int visibleCharacters = (int) Math.min(length, time / delay + 1);
        if (visibleCharacters == length) {
            return text;
        }

        return new CharacterRenderer(visibleCharacters, null).render(text);
    }

    public static Component blink(Component text, long elapsed, long visible, long hidden) {
        if (elapsed % (visible + hidden) < visible) {
            return text;
        }

        return new CharacterRenderer(0, null).render(text);
    }

    private static int countCharacters(Component component) {
        int count = 0;
        if (component instanceof TextComponent text) {
            Matcher matcher = CHARACTER.matcher(text.content());
            while (matcher.find()) {
                count++;
            }
        } else {
            count++;
        }

        for (Component child : component.children()) {
            count += countCharacters(child);
        }

        return count;
    }

    private static final class CharacterRenderer {

        private final int visibleCharacters;
        private final @Nullable IntFunction<TextColor> colors;
        private int index;

        private CharacterRenderer(int visibleCharacters, @Nullable IntFunction<TextColor> colors) {
            this.visibleCharacters = visibleCharacters;
            this.colors = colors;
        }

        private Component render(Component component) {
            List<Component> children = new ArrayList<>();
            Component result = component.children(List.of());

            if (component instanceof TextComponent text) {
                result = text.content("").children(List.of());
                Matcher matcher = CHARACTER.matcher(text.content());

                while (matcher.find()) {
                    String character = matcher.group();
                    int characterIndex = index++;

                    if (characterIndex >= visibleCharacters) {
                        // Keep the line breaks when hiding characters
                        if (character.contains("\n")) {
                            children.add(Component.text(character));
                        }
                        continue;
                    }

                    Component letter = Component.text(character);
                    children.add(colors != null ? letter.color(colors.apply(characterIndex)) : letter);
                }
            } else {
                int characterIndex = index++;
                if (characterIndex >= visibleCharacters) {
                    result = Component.empty().style(component.style());
                } else if (colors != null) {
                    result = result.color(colors.apply(characterIndex));
                }
            }

            for (Component child : component.children()) {
                children.add(render(child));
            }

            return result.children(children);
        }
    }
}
