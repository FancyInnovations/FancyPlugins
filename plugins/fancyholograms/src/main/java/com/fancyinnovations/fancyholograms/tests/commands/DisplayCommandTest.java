package com.fancyinnovations.fancyholograms.tests.commands;

import com.fancyinnovations.fancyholograms.api.data.BlockHologramData;
import com.fancyinnovations.fancyholograms.api.data.DisplayHologramData;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.hologram.edit.*;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import de.oliver.fancylib.colors.GlowingColor;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.joml.Vector3f;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.util.List;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class DisplayCommandTest {

    private TestPlayer viewer;
    private BukkitCommandActor actor;
    private TextHologramData data;
    private Hologram hologram;

    @FPBeforeEach
    public void setUp(Player player) {
        viewer = new TestPlayer(player);
        actor = viewer.actor();
        data = new TextHologramData(UUID.randomUUID().toString(), player.getLocation());
        hologram = mock(data);
    }

    private Hologram mock(DisplayHologramData display) {
        display.setPersistent(false);
        return new HologramMock(display);
    }

    @FPTest(name = "Background accepts a custom color, transparency and the default")
    public void testBackground(Player player) {
        Color color = Color.fromARGB(0x80224466);
        BackgroundCMD.INSTANCE.set(actor, hologram, color);
        expect(data.getBackground()).toEqual(color);
        BackgroundCMD.INSTANCE.set(actor, hologram, Hologram.TRANSPARENT);
        expect(data.getBackground()).toEqual(Hologram.TRANSPARENT);
        BackgroundCMD.INSTANCE.set(actor, hologram, null);
        expect(data.getBackground()).toBeNull();
    }

    @FPTest(name = "Billboard applies to text, item and block displays")
    public void testBillboard(Player player) {
        Hologram item = mock(new ItemHologramData(UUID.randomUUID().toString(), player.getLocation()));
        Hologram block = mock(new BlockHologramData(UUID.randomUUID().toString(), player.getLocation()));
        for (Hologram target : List.of(hologram, item, block)) {
            DisplayHologramData display = target.getData(DisplayHologramData.class);
            BillboardCMD.INSTANCE.set(actor, target, Display.Billboard.VERTICAL);
            expect(display.getBillboard()).toEqual(Display.Billboard.VERTICAL);
            display.consumeChanges();
            BillboardCMD.INSTANCE.set(actor, target, Display.Billboard.VERTICAL);
            expect(display.hasChanges()).toBe(false);
        }
    }

    @FPTest(name = "Block changes the material and rejects items that are not blocks")
    public void testBlock(Player player) {
        BlockHologramData block = new BlockHologramData(UUID.randomUUID().toString(), player.getLocation());
        Hologram target = mock(block);
        BlockCMD.INSTANCE.set(actor, target, Material.STONE);
        expect(block.getBlock()).toEqual(Material.STONE);

        block.consumeChanges();
        BlockCMD.INSTANCE.set(actor, target, Material.DIAMOND);
        expect(block.getBlock()).toEqual(Material.STONE);
        expect(block.hasChanges()).toBe(false);
    }

    @FPTest(name = "Block state edits preserve other properties and reject invalid keys and values")
    public void testBlockState(Player player) {
        BlockHologramData block = new BlockHologramData(UUID.randomUUID().toString(), player.getLocation());
        block.setBlock(Material.CHEST).setBlockStateProperty("facing", "north");
        Hologram target = mock(block);
        BlockStateCMD.INSTANCE.set(actor, target, "FACING", "south");
        BlockStateCMD.INSTANCE.set(actor, target, "waterlogged", "true");
        expect(block.getBlockStateProperties().get("facing")).toEqual("south");
        expect(block.getBlockStateProperties().get("waterlogged")).toEqual("true");

        block.consumeChanges();
        BlockStateCMD.INSTANCE.set(actor, target, "unknown", "true");
        BlockStateCMD.INSTANCE.set(actor, target, "facing", "up");
        expect(block.getBlockStateProperties().get("facing")).toEqual("south");
        expect(block.hasChanges()).toBe(false);
    }

    @FPTest(name = "Brightness edits preserve the other light channel")
    public void testBrightness(Player player) {
        BrightnessCMD.INSTANCE.set(actor, hologram, BrightnessCMD.BrightnessType.BLOCK, 1);
        expect(data.getBrightness()).toEqual(new Display.Brightness(1, 0));
        BrightnessCMD.INSTANCE.set(actor, hologram, BrightnessCMD.BrightnessType.SKY, 15);
        expect(data.getBrightness()).toEqual(new Display.Brightness(1, 15));
        BrightnessCMD.INSTANCE.set(actor, hologram, BrightnessCMD.BrightnessType.BLOCK, 7);
        expect(data.getBrightness()).toEqual(new Display.Brightness(7, 15));
    }

    @FPTest(name = "Glowing toggles white by default and supports explicit colors")
    public void testGlowing(Player player) {
        Hologram item = mock(new ItemHologramData(UUID.randomUUID().toString(), player.getLocation()));
        Hologram block = mock(new BlockHologramData(UUID.randomUUID().toString(), player.getLocation()));
        for (Hologram target : List.of(item, block)) {
            DisplayHologramData display = target.getData(DisplayHologramData.class);
            GlowingCMD.INSTANCE.glowing(actor, target, null);
            expect(display.getGlowingColor()).toEqual(GlowingColor.WHITE);
            GlowingCMD.INSTANCE.glowing(actor, target, GlowingColor.RED);
            expect(display.getGlowingColor()).toEqual(GlowingColor.RED);
            GlowingCMD.INSTANCE.glowing(actor, target, null);
            expect(display.getGlowingColor()).toEqual(GlowingColor.DISABLED);
        }
    }

    @FPTest(name = "Item uses the main hand and leaves the hologram unchanged when empty")
    public void testItem(Player player) {
        ItemHologramData item = new ItemHologramData(UUID.randomUUID().toString(), player.getLocation());
        Hologram target = mock(item);
        ItemStack held = new ItemStack(Material.DIAMOND, 3);
        viewer.setMainHand(held);
        ItemCMD.INSTANCE.set(actor, target);
        expect(item.getItemStack()).toEqual(held);

        item.consumeChanges();
        viewer.setMainHand(new ItemStack(Material.AIR));
        ItemCMD.INSTANCE.set(actor, target);
        expect(item.getItemStack()).toEqual(held);
        expect(item.hasChanges()).toBe(false);
    }

    @FPTest(name = "Line width accepts one pixel and ignores unchanged values")
    public void testLineWidth(Player player) {
        LineWidthCMD.INSTANCE.set(actor, hologram, 1);
        expect(data.getLineWidth()).toEqual(1);
        data.consumeChanges();
        LineWidthCMD.INSTANCE.set(actor, hologram, 1);
        expect(data.hasChanges()).toBe(false);
    }

    @FPTest(name = "Scale accepts one or three values and rejects invalid axes")
    public void testScale(Player player) {
        ScaleCMD.INSTANCE.scale(actor, hologram, new String[]{"1,5"});
        expect(data.getScale()).toEqual(new Vector3f(1.5f));
        ScaleCMD.INSTANCE.scale(actor, hologram, new String[]{"0.01", "2", "50"});
        expect(data.getScale()).toEqual(new Vector3f(0.01f, 2, 50));

        data.consumeChanges();
        ScaleCMD.INSTANCE.scale(actor, hologram, new String[]{"1", "2"});
        for (String invalid : List.of("0.009", "50.01", "NaN", "Infinity", "invalid")) {
            ScaleCMD.INSTANCE.scale(actor, hologram, new String[]{"1", invalid, "3"});
        }
        expect(data.getScale()).toEqual(new Vector3f(0.01f, 2, 50));
        expect(data.hasChanges()).toBe(false);
    }

    @FPTest(name = "See-through can be enabled and disabled independently of text shadow")
    public void testSeeThrough(Player player) {
        SeeThroughCMD.INSTANCE.set(actor, hologram, true);
        expect(data.isSeeThrough()).toBe(true);
        expect(data.hasTextShadow()).toBe(false);
        SeeThroughCMD.INSTANCE.set(actor, hologram, false);
        expect(data.isSeeThrough()).toBe(false);
    }

    @FPTest(name = "Shadow radius can be adjusted and reset without changing strength")
    public void testShadowRadius(Player player) {
        ShadowRadiusCMD.INSTANCE.set(actor, hologram, 2.5f);
        expect(data.getShadowRadius()).toEqual(2.5f);
        expect(data.getShadowStrength()).toEqual(1.0f);
        ShadowRadiusCMD.INSTANCE.set(actor, hologram, 0);
        expect(data.getShadowRadius()).toEqual(0.0f);
    }

    @FPTest(name = "Shadow strength accepts fractional values and skips repeated changes")
    public void testShadowStrength(Player player) {
        ShadowStrengthCMD.INSTANCE.set(actor, hologram, 0.25f);
        expect(data.getShadowStrength()).toEqual(0.25f);
        data.consumeChanges();
        ShadowStrengthCMD.INSTANCE.set(actor, hologram, 0.25f);
        expect(data.hasChanges()).toBe(false);
    }

    @FPTest(name = "Text alignment can switch between left, right and center")
    public void testTextAlignment(Player player) {
        for (TextDisplay.TextAlignment alignment : TextDisplay.TextAlignment.values()) {
            TextAlignmentCMD.INSTANCE.set(actor, hologram, alignment);
            expect(data.getTextAlignment()).toEqual(alignment);
        }
    }

    @FPTest(name = "Text opacity rounds percentages to bytes and rejects invalid percentages")
    public void testTextOpacity(Player player) {
        TextOpacityCMD.INSTANCE.set(actor, hologram, "0%");
        expect(Byte.toUnsignedInt(data.getTextOpacity())).toEqual(0);
        TextOpacityCMD.INSTANCE.set(actor, hologram, "50");
        expect(Byte.toUnsignedInt(data.getTextOpacity())).toEqual(128);
        TextOpacityCMD.INSTANCE.set(actor, hologram, "100%");
        expect(Byte.toUnsignedInt(data.getTextOpacity())).toEqual(255);

        data.consumeChanges();
        for (String invalid : List.of("-1%", "101", "NaN", "Infinity", "invalid")) {
            TextOpacityCMD.INSTANCE.set(actor, hologram, invalid);
        }
        expect(Byte.toUnsignedInt(data.getTextOpacity())).toEqual(255);
        expect(data.hasChanges()).toBe(false);
    }

    @FPTest(name = "Text shadow can be toggled without changing the display shadow")
    public void testTextShadow(Player player) {
        data.setShadowRadius(2);
        TextShadowCMD.INSTANCE.set(actor, hologram, true);
        expect(data.hasTextShadow()).toBe(true);
        TextShadowCMD.INSTANCE.set(actor, hologram, false);
        expect(data.hasTextShadow()).toBe(false);
        expect(data.getShadowRadius()).toEqual(2.0f);
    }
}
