package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import de.oliver.fancylib.colors.GlowingColor;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import static de.oliver.plugintests.Expectable.expect;

public class HologramStorageTest {

    @FPTest(name = "Deleting a grouped hologram keeps the other members")
    public void testGroupedDeletion(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData first = new TextHologramData("first", player.getLocation());
            TextHologramData second = new TextHologramData("second", player.getLocation()).setText(List.of("kept"));
            second.setGlowingColor(GlowingColor.RED);
            first.setFilePath("group");
            second.setFilePath("group");
            fixture.storage.saveBatchStrict(List.of(first, second));

            Collection<HologramData> loaded = fixture.storage.loadAllStrict();
            expect(loaded.size()).toEqual(2);
            HologramData member = loaded.stream().filter(data -> data.getName().equals("first")).findFirst().orElseThrow();
            expect(fixture.storage.delete(member)).toBe(true);

            List<HologramData> remaining = List.copyOf(fixture.storage.loadAllStrict());
            expect(remaining.size()).toEqual(1);
            TextHologramData kept = (TextHologramData) remaining.getFirst();
            expect(kept.getName()).toEqual("second");
            expect(kept.getText()).toEqual(List.of("kept"));
            expect(kept.getGlowingColor()).toEqual(GlowingColor.RED);
        }
    }

    @FPTest(name = "Deleting spawn.json leaves spawn/nested.json untouched")
    public void testDeletionBesideDirectory(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData spawn = new TextHologramData("spawn", player.getLocation());
            TextHologramData nested = new TextHologramData("nested", player.getLocation());
            nested.setFilePath("spawn/nested");
            fixture.storage.saveBatchStrict(List.of(spawn, nested));

            Path file = fixture.directory.resolve("spawn/nested.json");
            Files.writeString(file, "\n", StandardOpenOption.APPEND);
            byte[] original = Files.readAllBytes(file);
            expect(fixture.names()).toEqual(List.of("nested", "spawn"));
            expect(fixture.storage.delete(spawn)).toBe(true);
            expect(Files.notExists(fixture.directory.resolve("spawn.json"))).toBe(true);
            expect(fixture.names()).toEqual(List.of("nested"));
            fixture.storage.saveBatchStrict(fixture.storage.loadAllStrict());
            expect(Arrays.equals(original, Files.readAllBytes(file))).toBe(true);
        }
    }

    @FPTest(name = "Names starting with an underscore reload while disabled files stay hidden")
    public void testUnderscoreName(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData sign = new TextHologramData("_sign", player.getLocation());
            TextHologramData disabled = new TextHologramData("disabled", player.getLocation());
            disabled.setFilePath("_disabled");
            fixture.storage.saveBatchStrict(List.of(sign, disabled));
            expect(fixture.names()).toEqual(List.of("_sign"));
        }
    }

    @FPTest(name = "Legacy field names are read without mutating files during validation")
    public void testLegacyFieldNames(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData data = new TextHologramData("legacy", player.getLocation());
            data.setLinkedNpcName("shopkeeper").setVisibilityDistance(35);
            fixture.storage.saveBatchStrict(List.of(data));
            Path file = fixture.directory.resolve("legacy.json");
            String legacy = Files.readString(file)
                    .replace("world_name", "worldName")
                    .replace("visibility_distance", "visibilityDistance")
                    .replace("linked_npc_name", "linkedNpcName");
            Files.writeString(file, legacy);

            HologramData loaded = fixture.storage.loadAllStrict().iterator().next();
            expect(loaded.getWorldName()).toEqual(data.getWorldName());
            expect(loaded.getVisibilityDistance()).toEqual(35);
            expect(loaded.getLinkedNpcName()).toEqual("shopkeeper");
            expect(Files.readString(file)).toEqual(legacy);
        }
    }

    @FPTest(name = "Temporary holograms are skipped when saving a batch")
    public void testTemporaryHologram(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            HologramData temporary = new TextHologramData("temporary", player.getLocation()).setPersistent(false);
            TextHologramData persistent = new TextHologramData("persistent", player.getLocation());
            fixture.storage.saveBatchStrict(List.of(temporary, persistent));
            expect(Files.notExists(fixture.directory.resolve("temporary.json"))).toBe(true);
            expect(fixture.names()).toEqual(List.of("persistent"));
        }
    }

    @FPTest(name = "Strict loading and saving reject truncated JSON without overwriting it")
    public void testMalformedDocument(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData data = new TextHologramData("broken", player.getLocation());
            Path file = fixture.directory.resolve("broken.json");
            String truncated = "[{";
            Files.writeString(file, truncated);

            try {
                fixture.storage.loadAllStrict();
                throw new AssertionError("Strict load accepted a truncated file");
            } catch (IOException expected) {
                expect(Files.readString(file)).toEqual(truncated);
            }
            try {
                fixture.storage.saveBatchStrict(List.of(data));
                throw new AssertionError("Strict save accepted a truncated file");
            } catch (IOException expected) {
                expect(Files.readString(file)).toEqual(truncated);
            }
        }
    }

    private static final class Fixture implements AutoCloseable {
        private final Path directory;
        private final JsonStorage storage;

        private Fixture() throws IOException {
            directory = Files.createTempDirectory("fh-storage-test-");
            storage = new JsonStorage(directory.toFile());
        }

        private List<String> names() throws IOException {
            return storage.loadAllStrict().stream().map(HologramData::getName).sorted().toList();
        }

        @Override
        public void close() throws IOException {
            FileUtils.deleteDirectory(directory);
        }
    }
}
