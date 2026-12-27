package com.fancyinnovations.fancyholograms.tests.commands;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.hologram.InfoCMD;
import com.fancyinnovations.fancyholograms.commands.hologram.edit.*;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import de.oliver.fancylib.duration.FancyDuration;
import de.oliver.fancylib.translations.Translator;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.util.List;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class HologramEditTest {

    private TestPlayer viewer;
    private BukkitCommandActor actor;
    private TextHologramData data;
    private Hologram hologram;

    @FPBeforeEach
    public void setUp(Player player) {
        viewer = new TestPlayer(player);
        actor = viewer.actor();
        data = new TextHologramData(UUID.randomUUID().toString(), new Location(player.getWorld(), 10, 64, 20, 45, 10));
        data.setText(List.of("First", "Middle", "Last"));
        data.setPersistent(false);
        hologram = new HologramMock(data);
    }

    @FPTest(name = "Line numbers are one-based and invalid lines leave the text untouched")
    public void testLineNumberBoundaries(Player player) {
        SetLineCMD.INSTANCE.setLine(actor, hologram, 1, "Start");
        SetLineCMD.INSTANCE.setLine(actor, hologram, 3, "End");
        expect(data.getText()).toEqual(List.of("Start", "Middle", "End"));

        data.consumeChanges();
        SetLineCMD.INSTANCE.setLine(actor, hologram, 0, "Invalid");
        SetLineCMD.INSTANCE.setLine(actor, hologram, 4, "Invalid");
        expect(data.getText()).toEqual(List.of("Start", "Middle", "End"));
        expect(data.hasChanges()).toBe(false);
    }

    @FPTest(name = "Adding a line appends the full text, including on an empty hologram")
    public void testAddLine(Player player) {
        AddLineCMD.INSTANCE.addLine(actor, hologram, "New line");
        expect(data.getText()).toEqual(List.of("First", "Middle", "Last", "New line"));

        data.clearText();
        data.consumeChanges();
        AddLineCMD.INSTANCE.addLine(actor, hologram, "Only line");
        expect(data.getText()).toEqual(List.of("Only line"));
        expect(data.hasChanges()).toBe(true);
    }

    @FPTest(name = "Removing a line defaults to the last line and ignores invalid positions")
    public void testRemoveLine(Player player) {
        data.consumeChanges();
        RemoveLineCMD.INSTANCE.removeLine(actor, hologram, 0);
        RemoveLineCMD.INSTANCE.removeLine(actor, hologram, 4);
        expect(data.getText()).toEqual(List.of("First", "Middle", "Last"));
        expect(data.hasChanges()).toBe(false);

        RemoveLineCMD.INSTANCE.removeLine(actor, hologram, 1);
        expect(data.getText()).toEqual(List.of("Middle", "Last"));
        RemoveLineCMD.INSTANCE.removeLine(actor, hologram, null);
        expect(data.getText()).toEqual(List.of("Middle"));
        RemoveLineCMD.INSTANCE.removeLine(actor, hologram, null);
        expect(data.getText().isEmpty()).toBe(true);

        data.consumeChanges();
        RemoveLineCMD.INSTANCE.removeLine(actor, hologram, null);
        expect(data.getText().isEmpty()).toBe(true);
        expect(data.hasChanges()).toBe(false);
    }

    @FPTest(name = "Moving a line up swaps with the previous line and stops at the top")
    public void testMoveLineUp(Player player) {
        MoveUpCMD.INSTANCE.moveLineUp(actor, hologram, 3);
        expect(data.getText()).toEqual(List.of("First", "Last", "Middle"));
        MoveUpCMD.INSTANCE.moveLineUp(actor, hologram, 2);
        expect(data.getText()).toEqual(List.of("Last", "First", "Middle"));

        data.consumeChanges();
        MoveUpCMD.INSTANCE.moveLineUp(actor, hologram, 1);
        MoveUpCMD.INSTANCE.moveLineUp(actor, hologram, 4);
        expect(data.getText()).toEqual(List.of("Last", "First", "Middle"));
        expect(data.hasChanges()).toBe(false);
    }

    @FPTest(name = "Moving a line down swaps with the next line and stops at the bottom")
    public void testMoveLineDown(Player player) {
        MoveDownCMD.INSTANCE.moveLineDown(actor, hologram, 1);
        expect(data.getText()).toEqual(List.of("Middle", "First", "Last"));
        MoveDownCMD.INSTANCE.moveLineDown(actor, hologram, 2);
        expect(data.getText()).toEqual(List.of("Middle", "Last", "First"));

        data.consumeChanges();
        MoveDownCMD.INSTANCE.moveLineDown(actor, hologram, 0);
        MoveDownCMD.INSTANCE.moveLineDown(actor, hologram, 3);
        expect(data.getText()).toEqual(List.of("Middle", "Last", "First"));
        expect(data.hasChanges()).toBe(false);
    }

    @FPTest(name = "Inserting lines before and after the same line preserves order")
    public void testAddLineBeforeAndAfter(Player player) {
        AddLineBeforeCMD.INSTANCE.addLineBefore(actor, hologram, 2, "Before");
        AddLineAfterCMD.INSTANCE.addLineAfter(actor, hologram, 3, "After");
        expect(data.getText()).toEqual(List.of("First", "Before", "Middle", "After", "Last"));
    }

    @FPTest(name = "Swapping two lines leaves the other lines alone")
    public void testSwapLines(Player player) {
        SwapLinesCMD.INSTANCE.swapLines(actor, hologram, 1, 3);
        expect(data.getText()).toEqual(List.of("Last", "Middle", "First"));
        SwapLinesCMD.INSTANCE.swapLines(actor, hologram, 2, 2);
        SwapLinesCMD.INSTANCE.swapLines(actor, hologram, 0, 3);
        expect(data.getText()).toEqual(List.of("Last", "Middle", "First"));
    }

    @FPTest(name = "Moving uses absolute coordinates, hologram offsets and player offsets")
    public void testRelativeCoordinates(Player player) {
        move("~2.5", "~", "~-4", "~15", "~-5");
        expect(data.getLocation()).toEqual(new Location(player.getWorld(), 12.5, 64, 16, 60, 5));

        move("-10", "70", "0", "180", "30");
        expect(data.getLocation()).toEqual(new Location(player.getWorld(), -10, 70, 0, 0, 30));

        move("~~", "~~+1", "~~-2");
        Location expected = viewer.player().getLocation().add(0, 1, -2);
        expected.setYaw(0);
        expected.setPitch(30);
        expect(data.getLocation()).toEqual(expected);
    }

    @FPTest(name = "Invalid coordinates, yaw and pitch leave the original location unchanged")
    public void testInvalidCoordinates(Player player) {
        Location original = data.getLocation();
        data.consumeChanges();
        move("1", "2");
        move("1", "oops", "3");
        move("NaN", "2", "3");
        move("1", "~Infinity", "3");
        move("1", "2", "3", "1e100");
        move("1", "2", "3", "0", "bad");
        expect(data.getLocation()).toEqual(original);
        expect(data.hasChanges()).toBe(false);
    }

    private void move(String... coordinates) {
        MoveToCMD.INSTANCE.moveTo(actor, hologram, coordinates);
    }

    @FPTest(name = "Text intervals use milliseconds and disabled intervals display as disabled")
    public void testUpdateTextInterval(Player player) {
        checkInterval("500ms", 500);
        checkInterval("1s500ms", 1500);
        checkInterval("0ms", 0);
        checkInterval("off", -1);
    }

    private void checkInterval(String input, int millis) {
        UpdateTextIntervalCMD.INSTANCE.updateTextInterval(actor, hologram, FancyDuration.parse(input));
        expect(data.getTextUpdateInterval()).toEqual(millis);

        viewer.messages().clear();
        InfoCMD.INSTANCE.info(actor, hologram);
        Translator translator = FancyHologramsPlugin.get().getTranslator();
        Component expected = millis <= 0
                ? translator.translate("commands.hologram.info.update_text_interval_disabled").buildComponent()
                : translator.translate("commands.hologram.info.update_text_interval").replace("interval", input).buildComponent();
        expect(viewer.messages().contains(expected)).toBe(true);
    }
}
