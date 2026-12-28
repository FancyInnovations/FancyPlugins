package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.data.property.CustomComponentProviderTrait;
import com.fancyinnovations.fancyholograms.api.hologram.animation.AnimatedText;
import com.fancyinnovations.fancyholograms.hologram.HologramImpl;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.ListIterator;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class AnimatedTextTest {

    @FPTest(name = "An in-progress text read keeps its lines while the next animation check sees edits")
    public void testLineEditsDuringRead(Player player) {
        TextHologramData data = new TextHologramData(UUID.randomUUID().toString(), player.getLocation());
        data.setText(List.of("Title", "Before"));
        HologramImpl hologram = new HologramImpl(data);
        expect(hologram.hasTextAnimations()).toBe(false);

        ListIterator<String> reader = data.getText().listIterator();
        expect(reader.next()).toEqual("Title");
        data.removeLine(1);
        data.addLine("<animation:rainbow>After</animation>");

        expect(reader.next()).toEqual("Before");
        expect(hologram.hasTextAnimations()).toBe(true);
        expect(PlainTextComponentSerializer.plainText().serialize(hologram.getShownText(player))).toEqual("Title\nAfter");
    }

    @FPTest(name = "Editing lines in place refreshes static and animated text for players and previews")
    public void testTextChanges(Player player) {
        TextHologramData data = new TextHologramData(UUID.randomUUID().toString(), player.getLocation());
        data.setText(List.of("Title", "Before")).setTextUpdateInterval(-1);
        HologramImpl hologram = new HologramImpl(data);
        PlainTextComponentSerializer plain = PlainTextComponentSerializer.plainText();

        expect(hologram.hasTextAnimations()).toBe(false);
        expect(plain.serialize(hologram.getShownText(player))).toEqual("Title\nBefore");

        data.getText().set(1, "<animation:rainbow>First</animation>");
        expect(hologram.hasTextAnimations()).toBe(true);
        expect(plain.serialize(hologram.getShownText(player))).toEqual("Title\nFirst");
        expect(plain.serialize(hologram.getShownText(null))).toEqual("Title\nFirst");

        data.getText().set(1, "<animation:wave>Second</animation>");
        expect(plain.serialize(hologram.getShownText(null))).toEqual("Title\nSecond");
        expect(plain.serialize(hologram.getShownText(player))).toEqual("Title\nSecond");

        data.getText().set(1, "After");
        expect(hologram.hasTextAnimations()).toBe(false);
        expect(plain.serialize(hologram.getShownText(player))).toEqual("Title\nAfter");
    }

    @FPTest(name = "A custom component provider takes precedence until it is detached")
    public void testCustomComponentProvider(Player player) {
        TextHologramData data = new TextHologramData(UUID.randomUUID().toString(), player.getLocation());
        data.setText(List.of("<animation:blink>Hello</animation>"));
        HologramImpl hologram = new HologramImpl(data);
        CustomComponentProviderTrait provider = new CustomComponentProviderTrait(viewer -> Component.text("Custom"));

        expect(hologram.hasTextAnimations()).toBe(true);
        data.addTrait(provider);
        expect(hologram.hasTextAnimations()).toBe(false);
        data.getTraitTrait().removeTrait(provider);
        expect(hologram.hasTextAnimations()).toBe(true);
    }

    @FPTest(name = "Blink keeps surrounding text and line breaks while hidden")
    public void testBlink(Player player) {
        AnimatedText text = new AnimatedText("[<animation:blink>One\nTwo</animation>]", player);

        expect(render(text, 699)).toEqual("[One\nTwo]");
        expect(render(text, 700)).toEqual("[\n]");
        expect(render(text, 1199)).toEqual("[\n]");
        expect(render(text, 1200)).toEqual("[One\nTwo]");
    }

    @FPTest(name = "Typewriter reveals whole characters, holds the text and starts over")
    public void testTypewriter(Player player) {
        AnimatedText text = new AnimatedText("<animation:typewriter:100ms:200ms>e\u0301👋🏽!</animation>", player);

        expect(render(text, 0)).toEqual("e\u0301");
        expect(render(text, 99)).toEqual("e\u0301");
        expect(render(text, 100)).toEqual("e\u0301👋🏽");
        expect(render(text, 200)).toEqual("e\u0301👋🏽!");
        expect(render(text, 499)).toEqual("e\u0301👋🏽!");
        expect(render(text, 500)).toEqual("");
        expect(render(text, 1000)).toEqual("e\u0301");
    }

    @FPTest(name = "Frames respect individual durations and render animations within a frame")
    public void testFrames(Player player) {
        AnimatedText text = new AnimatedText("<animation:frames:1s:'<animation:blink>Open</animation>':500ms:'Closed'>!", player);

        expect(render(text, 0)).toEqual("Open!");
        expect(render(text, 700)).toEqual("!");
        expect(render(text, 1000)).toEqual("Closed!");
        expect(render(text, 1499)).toEqual("Closed!");
        expect(render(text, 1500)).toEqual("Open!");
    }

    @FPTest(name = "Separate animation tags keep their own timing and formatting")
    public void testMultipleAnimations(Player player) {
        AnimatedText text = new AnimatedText("<animation:blink:100ms:200ms><red>A</red></animation>"
                + "<animation:blink:200ms:100ms><blue>B</blue></animation>", player);

        expect(render(text, 0)).toEqual("AB");
        expect(LegacyComponentSerializer.legacyAmpersand().serialize(text.render(100))).toEqual("&9B");
        expect(render(text, 200)).toEqual("");
        expect(text.render(300)).toEqual(text.render(0));
    }

    @FPTest(name = "Rainbow cycles the colors in opposite directions without changing the text")
    public void testRainbow(Player player) {
        AnimatedText left = new AnimatedText("<animation:rainbow:1s:left>ABC</animation>", player);
        AnimatedText right = new AnimatedText("<animation:rainbow:1s:right>ABC</animation>", player);

        expect(render(left, 250)).toEqual("ABC");
        expect(left.render(250).equals(right.render(250))).toBe(false);
        expect(left.render(250)).toEqual(right.render(750));
        expect(left.render(1000)).toEqual(left.render(0));
    }

    @FPTest(name = "Wave uses the configured highlight color and direction")
    public void testWave(Player player) {
        AnimatedText right = new AnimatedText("<animation:wave:3s:blue:gold:right>X</animation>", player);
        AnimatedText left = new AnimatedText("<animation:wave:3s:blue:gold:left>X</animation>", player);

        expect(LegacyComponentSerializer.legacyAmpersand().serialize(right.render(1000))).toEqual("&6X");
        expect(right.render(1000).equals(left.render(1000))).toBe(false);
        expect(left.render(2000)).toEqual(right.render(1000));
        expect(right.render(3000)).toEqual(right.render(0));
    }

    @FPTest(name = "Invalid animation arguments leave the text readable and other animations working")
    public void testInvalidArguments(Player player) {
        AnimatedText text = new AnimatedText("<animation:blink:0ms>Keep</animation> <animation:blink>Hide</animation>", player);

        expect(render(text, 700)).toContain("Keep");
        expect(render(text, 700).contains("Hide")).toBe(false);
    }

    @FPTest(name = "Test animation inside a translation argument")
    public void testTranslationArgument(Player player) {
        AnimatedText animatedText = new AnimatedText("<lang:test:'<animation:blink>hello</animation>'>", player);

        String visible = MiniMessage.miniMessage().serialize(animatedText.render(0));
        String hidden = MiniMessage.miniMessage().serialize(animatedText.render(850));

        expect(visible.contains("hello")).toBe(true);
        expect(hidden.contains("hello")).toBe(false);
        expect(visible.contains("fancyholograms.animation.")).toBe(false);
        expect(hidden.contains("fancyholograms.animation.")).toBe(false);
    }

    private String render(AnimatedText text, long elapsed) {
        return PlainTextComponentSerializer.plainText().serialize(text.render(elapsed));
    }
}
