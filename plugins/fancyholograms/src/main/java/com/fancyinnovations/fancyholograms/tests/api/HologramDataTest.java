package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.data.builder.TextHologramBuilder;
import com.fancyinnovations.fancyholograms.api.data.property.Visibility;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.hologram.HologramType;
import de.oliver.fancylib.colors.GlowingColor;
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

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static de.oliver.plugintests.Expectable.expect;

public class HologramDataTest {

    @FPTest(name = "Copying a text hologram preserves its text, display and visibility settings")
    public void testCopyTextHologram(Player player) {
        Location location = new Location(null, 123.5, 64, -42, 45, 10);
        TextHologramData original = new TextHologramData("Original", location);
        original.setWorldName("unloaded_world");
        original.setText(List.of("first", "second"))
                .setLineWidth(180)
                .setBackground(Color.BLUE)
                .setTextAlignment(TextDisplay.TextAlignment.RIGHT)
                .setTextShadow(true)
                .setSeeThrough(true)
                .setTextUpdateInterval(500)
                .setTextOpacity((byte) 192)
                .setBillboard(Display.Billboard.FIXED)
                .setScale(new Vector3f(2, 3, 4))
                .setTranslation(new Vector3f(1, -2, 3))
                .setBrightness(new Display.Brightness(7, 12))
                .setShadowRadius(0.5f)
                .setShadowStrength(0.7f)
                .setInterpolationDuration(8)
                .setGlowingColor(GlowingColor.RED)
                .setVisibilityDistance(35)
                .setVisibility(Visibility.PERMISSION_REQUIRED)
                .setPersistent(false)
                .setLinkedNpcName("shopkeeper");

        TextHologramData copy = original.copy("Copy");
        expect(copy.getName()).toEqual("Copy");
        expect(copy.getFilePath()).toEqual("Copy");
        expect(copy.getType()).toEqual(HologramType.TEXT);
        expect(copy.getLocation()).toEqual(original.getLocation());
        expect(copy.getWorldName()).toEqual("unloaded_world");
        expect(copy.getText()).toEqual(original.getText());
        expect(copy.getLineWidth()).toEqual(180);
        expect(copy.getBackground()).toEqual(Color.BLUE);
        expect(copy.getTextAlignment()).toEqual(TextDisplay.TextAlignment.RIGHT);
        expect(copy.hasTextShadow()).toBe(true);
        expect(copy.isSeeThrough()).toBe(true);
        expect(copy.getTextUpdateInterval()).toEqual(500);
        expect(copy.getTextOpacity()).toEqual((byte) 192);
        expect(copy.getBillboard()).toEqual(Display.Billboard.FIXED);
        expect(copy.getScale()).toEqual(original.getScale());
        expect(copy.getTranslation()).toEqual(original.getTranslation());
        expect(copy.getBrightness()).toEqual(original.getBrightness());
        expect(copy.getShadowRadius()).toEqual(0.5f);
        expect(copy.getShadowStrength()).toEqual(0.7f);
        expect(copy.getInterpolationDuration()).toEqual(8);
        expect(copy.getGlowingColor()).toEqual(GlowingColor.RED);
        expect(copy.getVisibilityDistance()).toEqual(35);
        expect(copy.getVisibility()).toEqual(Visibility.PERMISSION_REQUIRED);
        expect(copy.isPersistent()).toBe(false);
        expect(copy.getLinkedNpcName()).toEqual("shopkeeper");

        copy.setLine(0, "edited").setVisibility(Visibility.ALL);
        expect(original.getText()).toEqual(List.of("first", "second"));
        expect(original.getVisibility()).toEqual(Visibility.PERMISSION_REQUIRED);
    }

    @FPTest(name = "Item holograms own their item stacks across copies")
    public void testCopyItemHologram(Player player) {
        ItemStack item = new ItemStack(Material.DIAMOND, 3);
        ItemHologramData original = new ItemHologramData("Original", player.getLocation());
        original.setItemStack(item).setGlowingColor(GlowingColor.RED).setInterpolationDuration(4);
        ItemHologramData copy = original.copy("Copy");
        expect(copy.getItemStack()).toEqual(item);
        expect(copy.getGlowingColor()).toEqual(GlowingColor.RED);
        expect(copy.getInterpolationDuration()).toEqual(4);

        item.setAmount(1);
        copy.getItemStack().setAmount(2);
        expect(original.getItemStack().getAmount()).toEqual(3);
        expect(copy.getItemStack().getAmount()).toEqual(2);
        expect(item.getAmount()).toEqual(1);
    }

    @FPTest(name = "Scale and translation vectors are independent of their inputs and copies")
    public void testCopyDisplayProperties(Player player) {
        Vector3f scale = new Vector3f(2, 3, 4);
        Vector3f translation = new Vector3f(4, 5, 6);
        TextHologramData original = new TextHologramData("Original", player.getLocation());
        original.setScale(scale).setTranslation(translation);
        TextHologramData copy = original.copy("Copy");

        scale.zero();
        translation.zero();
        copy.getScale().set(7, 8, 9);
        copy.getTranslation().set(10, 11, 12);
        expect(original.getScale()).toEqual(new Vector3f(2, 3, 4));
        expect(original.getTranslation()).toEqual(new Vector3f(4, 5, 6));
        expect(copy.getScale()).toEqual(new Vector3f(7, 8, 9));
        expect(copy.getTranslation()).toEqual(new Vector3f(10, 11, 12));
    }

    @FPTest(name = "Locations passed to and returned by a hologram are independent")
    public void testLocationIndependence(Player player) {
        Location location = player.getLocation();
        Location initial = location.clone();
        TextHologramData data = new TextHologramData("Test", location);
        location.add(1, 2, 3);
        expect(data.getLocation()).toEqual(initial);

        data.setLocation(location);
        Location updated = location.clone();
        location.add(4, 5, 6);
        data.getLocation().add(7, 8, 9);
        expect(data.getLocation()).toEqual(updated);
    }

    @FPTest(name = "Consuming an update leaves subsequent changes pending")
    public void testChangeTracking(Player player) {
        TextHologramData data = new TextHologramData("Test", player.getLocation());
        expect(data.consumeChanges()).toBe(false);
        data.setText(List.of("first")).setLineWidth(150);
        expect(data.consumeChanges()).toBe(true);
        expect(data.consumeChanges()).toBe(false);

        data.setText(List.of("first"));
        expect(data.hasChanges()).toBe(false);
        data.addLine("second");
        expect(data.hasChanges()).toBe(true);
        expect(data.consumeChanges()).toBe(true);
        expect(data.hasChanges()).toBe(false);
    }

    @FPTest(name = "Retrying an update queues it without firing another modification callback")
    public void testRetryUpdate(Player player) {
        TextHologramData data = new TextHologramData("Test", player.getLocation());
        AtomicInteger modifications = new AtomicInteger();
        data.setOnModify(modifications::incrementAndGet);
        data.addLine("new");
        expect(modifications.get()).toEqual(1);
        expect(data.consumeChanges()).toBe(true);

        data.retryUpdate();
        expect(modifications.get()).toEqual(1);
        expect(data.consumeChanges()).toBe(true);
        expect(data.consumeChanges()).toBe(false);
    }

    @FPTest(name = "Text opacity preserves unsigned byte boundaries")
    public void testTextOpacityBoundaries(Player player) {
        for (int opacity : List.of(0, 127, 128, 255)) {
            TextHologramData data = TextHologramBuilder.create("Test", player.getLocation())
                    .textOpacity(opacity)
                    .build().getData(TextHologramData.class);
            expect(Byte.toUnsignedInt(data.getTextOpacity())).toEqual(opacity);

            MemoryConfiguration section = new MemoryConfiguration();
            data.write(section, data.getName());
            expect(section.getInt("text_opacity")).toEqual(opacity);
            TextHologramData loaded = new TextHologramData("Loaded", player.getLocation());
            loaded.read(section, data.getName());
            expect(Byte.toUnsignedInt(loaded.getTextOpacity())).toEqual(opacity);
        }
    }

    @FPTest(name = "Default, transparent and custom text backgrounds stay distinct")
    public void testTransparentBackground(Player player) {
        TextHologramData data = new TextHologramData("Test", player.getLocation());
        expect(data.getBackground()).toBeNull();
        data.setBackground(Hologram.TRANSPARENT);
        expect(data.copy("Copy").getBackground()).toBe(Hologram.TRANSPARENT);

        TextHologramData custom = TextHologramBuilder.create("Custom", player.getLocation())
                .background("#CC224466")
                .build().getData(TextHologramData.class);
        expect(custom.getBackground()).toEqual(Color.fromARGB(0xCC224466));
        data.setBackground((Color) null);
        expect(data.getBackground()).toBeNull();
    }
}
