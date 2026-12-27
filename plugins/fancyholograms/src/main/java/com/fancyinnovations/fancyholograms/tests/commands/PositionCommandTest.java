package com.fancyinnovations.fancyholograms.tests.commands;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.data.property.Visibility;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.hologram.edit.*;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import com.fancyinnovations.fancyholograms.util.Formats;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.joml.Vector3f;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class PositionCommandTest {

    private TestPlayer viewer;
    private BukkitCommandActor actor;
    private TextHologramData data;
    private Hologram hologram;

    @FPBeforeEach
    public void setUp(Player player) {
        viewer = new TestPlayer(player);
        actor = viewer.actor();
        Location location = new Location(player.getWorld(), -2.25, 64.75, 4.875, 35, 20);
        data = new TextHologramData(UUID.randomUUID().toString(), location);
        data.setPersistent(false);
        hologram = new HologramMock(data);
    }

    @FPTest(name = "Center uses the current block even at negative coordinates and preserves height and rotation")
    public void testCenter(Player player) {
        CenterCMD.INSTANCE.set(actor, hologram);
        Location expected = new Location(player.getWorld(), -2.5, 64.75, 4.5, 35, 20);
        expect(data.getLocation()).toEqual(expected);

        Component message = FancyHologramsPlugin.get().getTranslator()
                .translate("commands.hologram.edit.position.updated")
                .withPrefix()
                .replace("hologram", data.getName())
                .replace("world", player.getWorld().getName())
                .replace("x", Formats.COORDINATES_DECIMAL.format(expected.x()))
                .replace("y", Formats.COORDINATES_DECIMAL.format(expected.y()))
                .replace("z", Formats.COORDINATES_DECIMAL.format(expected.z()))
                .buildComponent();
        expect(viewer.messages().getLast()).toEqual(message);
    }

    @FPTest(name = "Move here uses the player's position and keeps the hologram's rotation")
    public void testMoveHere(Player player) {
        Location expected = viewer.player().getLocation();
        expected.setYaw(35);
        expected.setPitch(20);

        MoveHereCMD.INSTANCE.moveHere(actor, hologram);
        expect(data.getLocation()).toEqual(expected);
    }

    @FPTest(name = "Move here refuses to move a hologram linked to an NPC")
    public void testMoveHereLinkedNpc(Player player) {
        data.setLinkedNpcName("shopkeeper");
        Location original = data.getLocation();
        data.consumeChanges();

        MoveHereCMD.INSTANCE.moveHere(actor, hologram);
        expect(data.getLocation()).toEqual(original);
        expect(data.hasChanges()).toBe(false);
    }

    @FPTest(name = "Yaw maps the command range to the display rotation and preserves pitch")
    public void testYaw(Player player) {
        Location expected = data.getLocation();
        RotationCMD.INSTANCE.yaw(actor, hologram, 0);
        expected.setYaw(-180);
        expect(data.getLocation()).toEqual(expected);

        RotationCMD.INSTANCE.yaw(actor, hologram, 360);
        expected.setYaw(180);
        expect(data.getLocation()).toEqual(expected);
    }

    @FPTest(name = "Pitch accepts fractional degrees and preserves yaw and position")
    public void testPitch(Player player) {
        Location expected = data.getLocation();
        RotationCMD.INSTANCE.pitch(actor, hologram, 42.5f);
        expected.setPitch(42.5f);
        expect(data.getLocation()).toEqual(expected);
    }

    @FPTest(name = "Uniform translation sets all three offsets without moving the hologram")
    public void testTranslateUniform(Player player) {
        Location original = data.getLocation();
        TranslateCMD.INSTANCE.translateUniform(actor, hologram, -0.5f);
        expect(data.getTranslation()).toEqual(new Vector3f(-0.5f, -0.5f, -0.5f));
        expect(data.getLocation()).toEqual(original);
    }

    @FPTest(name = "Translation sets each axis independently and ignores an unchanged offset")
    public void testTranslate(Player player) {
        TranslateCMD.INSTANCE.translate(actor, hologram, 1.5f, 0, -2);
        expect(data.getTranslation()).toEqual(new Vector3f(1.5f, 0, -2));

        data.consumeChanges();
        TranslateCMD.INSTANCE.translate(actor, hologram, 1.5f, 0, -2);
        expect(data.hasChanges()).toBe(false);
    }

    @FPTest(name = "Visibility can be changed between modes and ignores the current mode")
    public void testVisibility(Player player) {
        VisibilityCMD.INSTANCE.set(actor, hologram, Visibility.MANUAL);
        expect(data.getVisibility()).toBe(Visibility.MANUAL);

        data.consumeChanges();
        VisibilityCMD.INSTANCE.set(actor, hologram, Visibility.MANUAL);
        expect(data.hasChanges()).toBe(false);

        VisibilityCMD.INSTANCE.set(actor, hologram, Visibility.PERMISSION_REQUIRED);
        expect(data.getVisibility()).toBe(Visibility.PERMISSION_REQUIRED);
        VisibilityCMD.INSTANCE.set(actor, hologram, Visibility.ALL);
        expect(data.getVisibility()).toBe(Visibility.ALL);
    }

    @FPTest(name = "Visibility distance accepts a custom distance and resets to the configured default")
    public void testVisibilityDistance(Player player) {
        int defaultDistance = FancyHologramsPlugin.get().getHologramConfiguration().getDefaultVisibilityDistance();
        int distance = defaultDistance == 1 ? 2 : 1;
        VisibilityDistanceCMD.INSTANCE.set(actor, hologram, distance);
        expect(data.getVisibilityDistance()).toEqual(distance);

        data.consumeChanges();
        VisibilityDistanceCMD.INSTANCE.set(actor, hologram, distance);
        expect(data.hasChanges()).toBe(false);

        VisibilityDistanceCMD.INSTANCE.set(actor, hologram, -1);
        expect(data.getVisibilityDistance()).toEqual(defaultDistance);
    }
}
