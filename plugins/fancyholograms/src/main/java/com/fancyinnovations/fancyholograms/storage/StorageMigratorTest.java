package com.fancyinnovations.fancyholograms.storage;

import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static de.oliver.plugintests.Expectable.expect;

public class StorageMigratorTest {

    private static final String YAML = """
            version: 2
            holograms:
              _sign:
                type: TEXT
                location: {world: unloaded_world, x: 12345678.125, y: 64, z: 0}
                visibility_distance: 32
                text: [Welcome]
            """;

    @FPTest(name = "Migrated v2 holograms reload from disk immediately")
    public void testMigration(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            Files.writeString(fixture.source, YAML);
            expect(new StorageMigrator().migrate(fixture.source, fixture.directory)).toEqual(1);
            expect(Files.notExists(fixture.source)).toBe(true);
            expect(Files.readString(fixture.archive)).toEqual(YAML);

            List<HologramData> loaded = List.copyOf(new JsonStorage(fixture.directory.toFile()).loadAllStrict());
            expect(loaded.size()).toEqual(1);
            TextHologramData sign = (TextHologramData) loaded.getFirst();
            expect(sign.getName()).toEqual("_sign");
            expect(sign.getWorldName()).toEqual("unloaded_world");
            expect(sign.getLocation().getX()).toEqual(12345678.125);
            expect(sign.getText()).toEqual(List.of("Welcome"));
        }
    }

    @FPTest(name = "A JSON name conflict preserves both the existing file and the v2 source")
    public void testExistingHologram(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData existing = new TextHologramData("_sign", player.getLocation()).setText(List.of("Existing"));
            existing.setFilePath("group");
            new JsonStorage(fixture.directory.toFile()).saveBatchStrict(List.of(existing));
            Path file = fixture.directory.resolve("group.json");
            String original = Files.readString(file);

            fixture.expectFailure(YAML);
            expect(Files.readString(file)).toEqual(original);
        }
    }

    @FPTest(name = "Malformed YAML or an invalid v2 entry prevents partial migration")
    public void testBadInput(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            fixture.expectFailure("version: 2\nholograms: [");
            fixture.expectFailure(YAML + "  broken: {type: UNKNOWN, location: {world: world}}\n");
            fixture.expectFailure(YAML + "  missing_world: {type: TEXT}\n");
            fixture.expectFailure(YAML.replace("x: 12345678.125", "x: invalid"));
            fixture.expectFailure(YAML.replace("[Welcome]", "invalid"));
        }
    }

    private static final class Fixture implements AutoCloseable {
        private final Path root;
        private final Path source;
        private final Path archive;
        private final Path directory;

        private Fixture() throws IOException {
            root = Files.createTempDirectory("fh-migration-test-");
            source = root.resolve("holograms.yml");
            archive = root.resolve("holograms-old.yml");
            directory = root.resolve("data/holograms");
        }

        private void expectFailure(String yaml) throws IOException {
            Files.writeString(source, yaml);
            try {
                new StorageMigrator().migrate(source, directory);
                throw new AssertionError("Unexpected successful migration");
            } catch (IOException expected) {
                expect(Files.readString(source)).toEqual(yaml);
                expect(Files.notExists(archive)).toBe(true);
                expect(Files.notExists(directory.resolve("migrated"))).toBe(true);
            }
        }

        @Override
        public void close() throws IOException {
            FileUtils.deleteDirectory(root);
        }
    }
}
