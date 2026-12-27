package com.fancyinnovations.fancyholograms.tests.storage;

import com.fancyinnovations.fancyholograms.api.data.BlockHologramData;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.storage.StorageMigrator;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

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
            Map<String, HologramData> loaded = fixture.migrate(YAML);
            expect(loaded.keySet()).toEqual(Set.of("_sign"));
            TextHologramData sign = (TextHologramData) loaded.get("_sign");
            expect(sign.getWorldName()).toEqual("unloaded_world");
            expect(sign.getLocation().getX()).toEqual(12345678.125);
            expect(sign.getText()).toEqual(List.of("Welcome"));
        }
    }

    @FPTest(name = "A single v2 migration preserves text, item and block properties")
    public void testMigrationAllTypes(Player player) throws IOException, InvalidConfigurationException {
        try (Fixture fixture = new Fixture()) {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(YAML);
            yaml.set("holograms._sign.line_width", 165);
            yaml.set("holograms._sign.text_shadow", true);
            yaml.set("holograms._sign.text_opacity", 180);
            yaml.set("holograms._sign.billboard", "vertical");

            ItemStack diamonds = new ItemStack(Material.DIAMOND, 5);
            ConfigurationSection item = yaml.createSection("holograms.gems");
            item.set("type", "ITEM");
            item.set("location.world", player.getWorld().getName());
            item.set("location.y", 71.5);
            item.set("item", diamonds);
            item.set("scale_x", 1.5);

            ConfigurationSection block = yaml.createSection("holograms.log");
            block.set("type", "BLOCK");
            block.set("location.world", player.getWorld().getName());
            block.set("block", "minecraft:oak_log[axis=x]");
            block.set("block_brightness", 6);
            block.set("sky_brightness", 13);

            Map<String, HologramData> loaded = fixture.migrate(yaml.saveToString());
            expect(loaded.keySet()).toEqual(Set.of("_sign", "gems", "log"));
            TextHologramData sign = (TextHologramData) loaded.get("_sign");
            expect(sign.getText()).toEqual(List.of("Welcome"));
            expect(sign.getLineWidth()).toEqual(165);
            expect(sign.hasTextShadow()).toBe(true);
            expect(sign.getTextOpacity()).toEqual((byte) 180);
            expect(sign.getBillboard()).toEqual(Display.Billboard.VERTICAL);
            expect(sign.getVisibilityDistance()).toEqual(32);

            ItemHologramData gems = (ItemHologramData) loaded.get("gems");
            expect(gems.getItemStack()).toEqual(diamonds);
            expect(gems.getLocation().getY()).toEqual(71.5);
            expect(gems.getScale().x()).toEqual(1.5f);

            BlockHologramData log = (BlockHologramData) loaded.get("log");
            expect(log.getBlock()).toEqual(Material.OAK_LOG);
            expect(log.getBlockStateProperties().get("axis")).toEqual("x");
            expect(log.getBrightness()).toEqual(new Display.Brightness(6, 13));
        }
    }

    @FPTest(name = "Migration never overwrites a previous archive or migrated directory")
    public void testMigrationExistingArchive(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            Files.writeString(fixture.archive, "previous archive");
            fixture.expectFailure(YAML);
            expect(Files.readString(fixture.archive)).toEqual("previous archive");
            expect(Files.notExists(fixture.directory)).toBe(true);
        }

        try (Fixture fixture = new Fixture()) {
            Path migrated = Files.createDirectories(fixture.directory.resolve("migrated"));
            Path previous = Files.writeString(migrated.resolve("previous.json"), "[]");
            fixture.expectFailure(YAML);
            expect(Files.readString(previous)).toEqual("[]");
            expect(Files.notExists(migrated.resolve("_sign.json"))).toBe(true);
            expect(Files.notExists(fixture.archive)).toBe(true);
        }
    }

    @FPTest(name = "Migration preserves names with slashes, underscores and Unicode in flat files")
    public void testMigrationSpecialNames(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            String yaml = YAML + """
                      'shop/入口': {type: TEXT, location: {world: world}, text: [Shop]}
                      '_shop/入口': {type: TEXT, location: {world: world}, text: [Entrance]}
                      'hall\\exit': {type: TEXT, location: {world: world}, text: [Exit]}
                    """;
            Map<String, HologramData> loaded = fixture.migrate(yaml);
            expect(loaded.keySet()).toEqual(Set.of("_sign", "shop/入口", "_shop/入口", "hall\\exit"));
            expect(loaded.get("_sign").getFilePath()).toEqual("migrated/_sign");
            expect(loaded.get("shop/入口").getFilePath()).toEqual("migrated/shop-入口");
            expect(loaded.get("_shop/入口").getFilePath()).toEqual("migrated/hologram_shop-入口");
            expect(loaded.get("hall\\exit").getFilePath()).toEqual("migrated/hall-exit");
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

        private Map<String, HologramData> migrate(String yaml) throws IOException {
            Files.writeString(source, yaml);
            int count = new StorageMigrator().migrate(source, directory);
            expect(Files.notExists(source)).toBe(true);
            expect(Files.readString(archive)).toEqual(yaml);
            JsonStorage storage = new JsonStorage(directory.toFile());
            Map<String, HologramData> loaded = storage.loadAllStrict().stream()
                    .collect(Collectors.toMap(HologramData::getName, Function.identity()));
            expect(count).toEqual(loaded.size());
            return loaded;
        }

        private void expectFailure(String yaml) throws IOException {
            Files.writeString(source, yaml);
            boolean hadArchive = Files.exists(archive);
            Path migrated = directory.resolve("migrated");
            boolean hadMigrated = Files.exists(migrated);
            try {
                new StorageMigrator().migrate(source, directory);
                throw new AssertionError("Unexpected successful migration");
            } catch (IOException expected) {
                expect(Files.readString(source)).toEqual(yaml);
                expect(Files.exists(archive)).toBe(hadArchive);
                expect(Files.exists(migrated)).toBe(hadMigrated);
            }
        }

        @Override
        public void close() throws IOException {
            FileUtils.deleteDirectory(root);
        }
    }
}
