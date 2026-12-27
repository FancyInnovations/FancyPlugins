package com.fancyinnovations.fancyholograms.tests.commands;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.hologram.CopyCMD;
import com.fancyinnovations.fancyholograms.commands.hologram.ListCMD;
import com.fancyinnovations.fancyholograms.commands.hologram.NearbyCMD;
import com.fancyinnovations.fancyholograms.commands.hologram.SelectCMD;
import com.fancyinnovations.fancyholograms.commands.hologram.TeleportCMD;
import com.fancyinnovations.fancyholograms.config.FHConfiguration;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.registry.HologramRegistryImpl;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import com.fancyinnovations.fancyholograms.tests.mocks.TestRegistry;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import de.oliver.fancylib.translations.Translator;
import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class GeneralCommandTest {

    private final Translator translator = FancyHologramsPlugin.get().getTranslator();
    private TestPlayer viewer;
    private BukkitCommandActor actor;
    private Path directory;
    private JsonStorage storage;
    private HologramRegistryImpl registry;

    @FPBeforeEach
    public void setUp(Player player) throws IOException {
        viewer = new TestPlayer(player);
        actor = viewer.actor();
        directory = Files.createTempDirectory("fh-general-commands-");
        storage = new JsonStorage(directory.resolve("holograms").toFile());
        FHConfiguration config = new FHConfiguration();
        config.init(directory.resolve("config.yml").toString());
        registry = new TestRegistry(config, storage);
    }

    @FPAfterEach
    public void tearDown(Player player) throws IOException {
        try {
            if (registry != null) {
                registry.clear();
            }
        } finally {
            if (directory != null) {
                FileUtils.deleteDirectory(directory);
            }
        }
    }

    private Hologram register(double distance) {
        Location location = viewer.player().getLocation().add(distance, 0, 0);
        Hologram hologram = new HologramMock(new TextHologramData(UUID.randomUUID().toString(), location));
        registry.register(hologram);
        return hologram;
    }

    @FPTest(name = "Copy uses the player's position and keeps the original text and rotation")
    public void testCopy(Player player) throws IOException {
        CopyCMD command = new CopyCMD(registry);
        Hologram source = register(5);
        TextHologramData original = source.getData(TextHologramData.class);
        original.setText(List.of("Original"));
        Location start = original.getLocation();
        start.setYaw(75);
        start.setPitch(-25);
        original.setLocation(start);

        command.copy(actor, source, original.getName());
        command.copy(actor, source, "invalid.name");
        expect(registry.getAll().size()).toEqual(1);
        expect(storage.loadAllStrict().isEmpty()).toBe(true);

        String name = UUID.randomUUID().toString();
        command.copy(actor, source, name);
        TextHologramData copy = registry.mustGet(name).getData(TextHologramData.class);
        Location destination = viewer.player().getLocation();
        destination.setYaw(75);
        destination.setPitch(-25);
        expect(copy.getLocation()).toEqual(destination);
        expect(copy.getText()).toEqual(original.getText());
        expect(copy.getFilePath()).toEqual(name);
        expect(storage.loadAllStrict().stream().map(HologramData::getName).toList()).toEqual(List.of(name));

        copy.setLine(0, "Changed");
        expect(original.getText()).toEqual(List.of("Original"));
        expect(original.getLocation()).toEqual(start);
    }

    @FPTest(name = "List paginates persistent holograms and rejects pages past the end")
    public void testList(Player player) {
        ListCMD command = new ListCMD(registry);
        Hologram temporary = register(1);
        temporary.getData().setPersistent(false);
        command.list(actor, null);
        expect(viewer.messages().getLast()).toEqual(translator.translate("commands.hologram.list.empty")
                .withPrefix().buildComponent());

        List<String> names = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            names.add(register(i).getData().getName());
        }

        viewer.messages().clear();
        command.list(actor, 0);
        List<String> first = entries(2);
        expect(first.size()).toEqual(10);

        viewer.messages().clear();
        command.list(actor, 2);
        List<String> second = entries(2);
        expect(second.size()).toEqual(1);

        String output = String.join("\n", first) + "\n" + second.getFirst();
        for (String name : names) {
            expect(output).toContain(name);
        }
        expect(output.contains(temporary.getData().getName())).toBe(false);

        command.list(actor, 3);
        expect(viewer.messages().getLast()).toEqual(translator.translate("commands.hologram.list.page_out_of_bounds")
                .withPrefix().replace("page", "3").replace("max", "2").buildComponent());
    }

    @FPTest(name = "Nearby includes the radius boundary and sorts persistent holograms by distance")
    public void testNearby(Player player) {
        viewer.player().teleportAsync(new Location(player.getWorld(), 0, 64, 0));
        NearbyCMD command = new NearbyCMD(registry);
        Hologram boundary = register(10);
        Hologram near = register(3);
        register(10.5);
        register(1).getData().setPersistent(false);
        register(0).getData().setWorldName("other-" + UUID.randomUUID());

        command.nearby(actor, 10);
        List<String> output = entries(1);
        expect(output.size()).toEqual(2);
        expect(output.getFirst()).toContain(near.getData().getName());
        expect(output.getLast()).toContain(boundary.getData().getName());

        command.nearby(actor, 2);
        expect(viewer.messages().getLast()).toEqual(translator.translate("commands.hologram.nearby.none_found")
                .withPrefix().replace("range", "2").buildComponent());
    }

    private List<String> entries(int headerLines) {
        return viewer.messages().stream()
                .skip(headerLines)
                .map(PlainTextComponentSerializer.plainText()::serialize)
                .toList();
    }

    @FPTest(name = "Selecting another hologram replaces the previous player selection")
    public void testSelect(Player player) {
        Hologram first = register(1);
        Hologram second = register(2);
        PersistentDataContainer data = viewer.player().getPersistentDataContainer();
        expect(data.has(SelectCMD.SELECTED_HOLOGRAM_KEY)).toBe(false);

        SelectCMD.INSTANCE.select(actor, first);
        expect(data.get(SelectCMD.SELECTED_HOLOGRAM_KEY, PersistentDataType.STRING))
                .toEqual(first.getData().getName());
        SelectCMD.INSTANCE.select(actor, second);
        expect(data.get(SelectCMD.SELECTED_HOLOGRAM_KEY, PersistentDataType.STRING))
                .toEqual(second.getData().getName());
    }

    @FPTest(name = "Teleport moves the player only when the destination world is loaded")
    public void testTeleport(Player player) {
        Hologram hologram = register(10);
        Location destination = hologram.getData().getLocation();
        TeleportCMD.INSTANCE.teleport(actor, hologram);
        expect(viewer.player().getLocation()).toEqual(destination);
        expect(viewer.messages().getLast()).toEqual(translator.translate("commands.hologram.teleport.success")
                .withPrefix().replace("hologram", hologram.getData().getName()).buildComponent());

        hologram.getData().setLocation(new Location(null, 0, 64, 0));
        TeleportCMD.INSTANCE.teleport(actor, hologram);
        expect(viewer.player().getLocation()).toEqual(destination);
        expect(viewer.messages().getLast()).toEqual(translator.translate("commands.hologram.teleport.world_not_loaded")
                .withPrefix().buildComponent());
    }
}
