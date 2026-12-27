package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.api.HologramRegistry;
import com.fancyinnovations.fancyholograms.api.data.BlockHologramData;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.data.builder.BlockHologramBuilder;
import com.fancyinnovations.fancyholograms.api.data.builder.ItemHologramBuilder;
import com.fancyinnovations.fancyholograms.api.data.builder.TextHologramBuilder;
import com.fancyinnovations.fancyholograms.api.data.property.Visibility;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.trait.builtin.DebugTrait;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class HologramBuilderTest {

    @FPTest(name = "Test basic text hologram builder")
    public void testTextHologramBuilder(Player player) {
        Location location = player.getLocation();
        Hologram hologram = TextHologramBuilder.create("Test", location).build();

        expect(hologram).toBeDefined();
        expect(hologram.getData()).toBeDefined();
        expect(hologram.getData().getName()).toEqual("Test");
        expect(hologram.getData().getLocation()).toEqual(location);
        expect(hologram.getData().getType()).toEqual(HologramType.TEXT);

        if (!(hologram.getData() instanceof TextHologramData data)) {
            throw new AssertionError("Hologram is not a text hologram");
        }
        expect(data.getTextOpacity()).toEqual(TextHologramData.DEFAULT_TEXT_OPACITY);
        expect(data.getLineWidth()).toEqual(1000);
    }

    @FPTest(name = "Test text hologram builder with one line")
    public void testTextHologramBuilderWithOneLine(Player player) {
        Hologram hologram = TextHologramBuilder.create("Test", player.getLocation())
                .text("Custom line")
                .build();

        if (!(hologram.getData() instanceof TextHologramData data)) {
            throw new AssertionError("Hologram is not a text hologram");
        }

        expect(data.getText().size()).toEqual(1);
        expect(data.getText().getFirst()).toEqual("Custom line");
    }

    @FPTest(name = "Text builder preserves the order of multiple lines")
    public void testTextHologramBuilderWithMultipleLines(Player player) {
        Hologram hologram = TextHologramBuilder.create("Test", player.getLocation())
                .text("Custom line", "Another line", "Yet another line")
                .build();

        if (!(hologram.getData() instanceof TextHologramData data)) {
            throw new AssertionError("Hologram is not a text hologram");
        }

        expect(data.getText()).toEqual(List.of("Custom line", "Another line", "Yet another line"));
    }

    @FPTest(name = "Text builder accepts a list of lines")
    public void testTextHologramBuilderWithList(Player player) {
        Hologram hologram = TextHologramBuilder.create("Test", player.getLocation())
                .text(List.of("Custom line", "Another line", "Yet another line"))
                .build();

        if (!(hologram.getData() instanceof TextHologramData data)) {
            throw new AssertionError("Hologram is not a text hologram");
        }

        expect(data.getText()).toEqual(List.of("Custom line", "Another line", "Yet another line"));
    }

    @FPTest(name = "Text from builders and immutable lists supports line edits before a reload")
    public void testEditableText(Player player) {
        TextHologramData data = TextHologramBuilder.create("Test", player.getLocation())
                .text("hello", "world")
                .build().getData(TextHologramData.class);

        data.consumeChanges();
        data.setLine(0, "edited").addLine("new").removeLine(1);
        expect(data.getText()).toEqual(List.of("edited", "new"));
        expect(data.hasChanges()).toBe(true);

        data.setText(List.of("replacement")).clearText();
        expect(data.getText().isEmpty()).toBe(true);
    }

    @FPTest(name = "Text edits are independent of the caller's list and hologram copies")
    public void testTextOwnership(Player player) {
        List<String> lines = new ArrayList<>(List.of("original"));
        TextHologramData data = new TextHologramData("Test", player.getLocation()).setText(lines);
        TextHologramData copy = data.copy("TestCopy");

        lines.add("external");
        data.setLine(0, "edited");
        expect(lines).toEqual(List.of("original", "external"));
        expect(data.getText()).toEqual(List.of("edited"));
        expect(copy.getText()).toEqual(List.of("original"));
    }

    @FPTest(name = "Test text hologram builder with properties")
    public void testTextHologramBuilderWithProperties(Player player) {
        Hologram hologram = TextHologramBuilder.create("Test", player.getLocation())
                .text("Custom line")
                .background(Color.BLACK)
                .textAlignment(TextDisplay.TextAlignment.LEFT)
                .textShadow(true)
                .seeThrough(true)
                .updateTextInterval(420)
                .textOpacity(128)
                .visibilityDistance(42)
                .visibility(Visibility.ALL)
                .persistent(false)
                .linkedNpcName("TestNPC")
                .trait(DebugTrait.class)
                .billboard(Display.Billboard.FIXED)
                .scale(3, 5, 6)
                .translation(1, 2, 3)
                .brightness(7, 3)
                .shadowRadius(0.5f)
                .shadowStrength(0.7f)
                .interpolationDuration(100)
                .build();

        if (!(hologram.getData() instanceof TextHologramData data)) {
            throw new AssertionError("Hologram is not a text hologram");
        }

        expect(data.getText().size()).toEqual(1);
        expect(data.getText().getFirst()).toEqual("Custom line");
        expect(data.getBackground()).toEqual(Color.BLACK);
        expect(data.getTextAlignment()).toEqual(TextDisplay.TextAlignment.LEFT);
        expect(data.hasTextShadow()).toBe(true);
        expect(data.isSeeThrough()).toBe(true);
        expect(data.getTextUpdateInterval()).toEqual(420);
        expect(data.getTextOpacity()).toEqual((byte) 128);
        expect(data.getVisibilityDistance()).toEqual(42);
        expect(data.getVisibility()).toEqual(Visibility.ALL);
        expect(data.isPersistent()).toBe(false);
        expect(data.getLinkedNpcName()).toEqual("TestNPC");
        expect(data.getTraitTrait().isTraitAttached(DebugTrait.class)).toBe(true);
        expect(data.getBillboard()).toEqual(Display.Billboard.FIXED);
        expect(data.getScale()).toEqual(new Vector3f(3, 5, 6));
        expect(data.getTranslation()).toEqual(new Vector3f(1, 2, 3));
        expect(data.getBrightness()).toEqual(new Display.Brightness(7, 3));
        expect(data.getShadowRadius()).toEqual(0.5f);
        expect(data.getShadowStrength()).toEqual(0.7f);
        expect(data.getInterpolationDuration()).toEqual(100);
    }

    @FPTest(name = "Test text hologram builder with text opacity")
    public void testTextHologramBuilderWithTextOpacity(Player player) {
        Hologram hologram = TextHologramBuilder.create("Test", player.getLocation())
                .textOpacity(200)
                .build();

        if (!(hologram.getData() instanceof TextHologramData data)) {
            throw new AssertionError("Hologram is not a text hologram");
        }

        expect(data.getTextOpacity()).toEqual((byte) 200);

        TextHologramData copy = data.copy("TestCopy");
        expect(copy.getTextOpacity()).toEqual((byte) 200);
    }

    @FPTest(name = "Test text hologram builder with line width")
    public void testTextHologramBuilderWithLineWidth(Player player) {
        Hologram hologram = TextHologramBuilder.create("Test", player.getLocation())
                .lineWidth(160)
                .build();

        if (!(hologram.getData() instanceof TextHologramData data)) {
            throw new AssertionError("Hologram is not a text hologram");
        }

        expect(data.getLineWidth()).toEqual(160);
        TextHologramData copy = data.copy("TestCopy");
        expect(copy.getLineWidth()).toEqual(160);

        data.consumeChanges();
        data.setLineWidth(160);
        expect(data.hasChanges()).toBe(false);

        data.setLineWidth(200);
        expect(data.hasChanges()).toBe(true);
        expect(data.getLineWidth()).toEqual(200);
        expect(copy.getLineWidth()).toEqual(160);

        try {
            data.setLineWidth(0);
            throw new AssertionError("A line width of zero should be rejected");
        } catch (IllegalArgumentException expected) {
            expect(data.getLineWidth()).toEqual(200);
        }
    }

    @FPTest(name = "Test that copying manual visibility preserves distant viewers")
    public void testCopyManualVisibility(Player player) {
        Hologram hologram = TextHologramBuilder.create(UUID.randomUUID().toString(), player.getLocation())
                .visibility(Visibility.MANUAL)
                .persistent(false)
                .build();
        TextHologramData data = (TextHologramData) hologram.getData();
        Visibility.ManualVisibility.addDistantViewer(hologram, player.getUniqueId());

        try {
            data.copy(data.getName()).setLineWidth(160);
            expect(Visibility.ManualVisibility.canSee(player, hologram)).toBe(true);
        } finally {
            Visibility.ManualVisibility.remove(hologram);
        }
    }

    @FPTest(name = "Missing v2 text receives an editable fallback")
    public void testEditableFallbackText(Player player) {
        TextHologramData data = new TextHologramData("Test", player.getLocation());
        MemoryConfiguration section = new MemoryConfiguration();
        section.set("location.world", player.getWorld().getName());
        data.read(section, data.getName());
        data.setLine(0, "edited");
        expect(data.getText()).toEqual(List.of("edited"));
    }

    @FPTest(name = "Loading v2 preserves an empty text list and exact coordinates")
    public void testV2EmptyTextAndLocation(Player player) {
        TextHologramData data = new TextHologramData("Test", new Location(null, 0, 0, 0));
        MemoryConfiguration section = new MemoryConfiguration();
        section.set("location.world", player.getWorld().getName());
        section.set("location.x", 12_345_678.125);
        section.set("location.y", 64.123456789);
        section.set("location.z", -9_876_543.25);
        section.set("text", List.of());

        data.read(section, data.getName());
        expect(data.getWorldName()).toEqual(player.getWorld().getName());
        expect(data.getLocation().getX()).toEqual(12_345_678.125);
        expect(data.getLocation().getY()).toEqual(64.123456789);
        expect(data.getLocation().getZ()).toEqual(-9_876_543.25);
        expect(data.getText().isEmpty()).toBe(true);
        data.addLine("first");
        expect(data.getText()).toEqual(List.of("first"));
    }

    @FPTest(name = "Test item hologram builder")
    public void testItemHologramBuilder(Player player) {
        ItemStack item = new ItemStack(Material.DIAMOND_PICKAXE);
        Location location = player.getLocation();

        Hologram hologram = ItemHologramBuilder.create("Test", location)
                .item(item)
                .build();

        expect(hologram).toBeDefined();
        expect(hologram.getData()).toBeDefined();
        expect(hologram.getData().getName()).toEqual("Test");
        expect(hologram.getData().getLocation()).toEqual(location);
        expect(hologram.getData().getType()).toEqual(HologramType.ITEM);

        if (!(hologram.getData() instanceof ItemHologramData data)) {
            throw new AssertionError("Hologram is not an item hologram");
        }

        expect(data.getItemStack()).toEqual(item);
    }

    @FPTest(name = "Test block hologram builder")
    public void testBlockHologramBuilder(Player player) {
        Location location = player.getLocation();
        Hologram hologram = BlockHologramBuilder.create("Test", location)
                .block(Material.DIRT)
                .build();

        expect(hologram).toBeDefined();
        expect(hologram.getData()).toBeDefined();
        expect(hologram.getData().getName()).toEqual("Test");
        expect(hologram.getData().getLocation()).toEqual(location);
        expect(hologram.getData().getType()).toEqual(HologramType.BLOCK);

        if (!(hologram.getData() instanceof BlockHologramData data)) {
            throw new AssertionError("Hologram is not a block hologram");
        }

        expect(data.getBlock()).toEqual(Material.DIRT);
    }

    @FPTest(name = "Test block hologram builder with block state property")
    public void testBlockHologramBuilderWithBlockStateProperty(Player player) {
        Hologram hologram = BlockHologramBuilder.create("Test", player.getLocation())
                .block(Material.STRUCTURE_BLOCK, "mode", "save")
                .build();

        if (!(hologram.getData() instanceof BlockHologramData data)) {
            throw new AssertionError("Hologram is not a block hologram");
        }

        expect(data.getBlock()).toEqual(Material.STRUCTURE_BLOCK);
        expect(data.getBlockStateProperties().get("mode")).toEqual("save");
    }

    @FPTest(name = "Test block hologram builder with block state fluent method")
    public void testBlockHologramBuilderWithBlockStateFluent(Player player) {
        Hologram hologram = BlockHologramBuilder.create("Test", player.getLocation())
                .block(Material.CHEST)
                .blockState("facing", "south")
                .build();

        if (!(hologram.getData() instanceof BlockHologramData data)) {
            throw new AssertionError("Hologram is not a block hologram");
        }

        expect(data.getBlock()).toEqual(Material.CHEST);
        expect(data.getBlockStateProperties().get("facing")).toEqual("south");

        BlockHologramData copy = data.copy("TestCopy");
        expect(copy.getBlock()).toEqual(Material.CHEST);
        expect(copy.getBlockStateProperties().get("facing")).toEqual("south");

        // Mutating copy should not mutate original
        copy.setBlockStateProperty("facing", "north");
        expect(copy.getBlockStateProperties().get("facing")).toEqual("north");
        expect(data.getBlockStateProperties().get("facing")).toEqual("south");
    }

    @FPTest(name = "Test hologram builder registering")
    public void testHologramBuilderRegistering(Player player) {
        HologramRegistry registry = FancyHologramsPlugin.get().getRegistry();
        String hologramName = UUID.randomUUID().toString();
        Location location = player.getLocation();
        Hologram hologram = TextHologramBuilder.create(hologramName, location)
                .text("Custom line")
                .visibility(Visibility.MANUAL)
                .persistent(false)
                .buildAndRegister();

        try {
            expect(registry.get(hologramName).orElseThrow()).toBe(hologram);
            expect(hologram.getData().getName()).toEqual(hologramName);
            expect(hologram.getData().getLocation()).toEqual(location);
            expect(hologram.getData().getType()).toEqual(HologramType.TEXT);
            expect(hologram.getData().isPersistent()).toBe(false);
        } finally {
            registry.unregister(hologram);
        }
        expect(registry.contains(hologramName)).toBe(false);
    }

}
