package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.api.data.BlockHologramData;
import com.fancyinnovations.fancyholograms.api.data.DisplayHologramData;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.data.property.Visibility;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.oliver.fancylib.colors.GlowingColor;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.joml.Vector3f;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class HologramStorageTest {

    @FPTest(name = "Text, display and visibility settings survive a JSON round trip")
    public void testTextHologramRoundTrip(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            Location location = new Location(player.getWorld(), -42.125, 87.75, 4.5, 135, -25);
            TextHologramData sign = new TextHologramData("sign", location);
            sign.setText(List.of("<gold>Shop", "", "Prices • 20% off"))
                    .setLineWidth(145)
                    .setBackground(Color.fromARGB(0x80243648))
                    .setTextAlignment(TextDisplay.TextAlignment.RIGHT)
                    .setTextShadow(true)
                    .setSeeThrough(true)
                    .setTextUpdateInterval(35)
                    .setTextOpacity((byte) 200)
                    .setBillboard(Display.Billboard.FIXED)
                    .setScale(new Vector3f(2, 1.5f, 0.75f))
                    .setTranslation(new Vector3f(0.5f, -1, 3))
                    .setBrightness(new Display.Brightness(7, 12))
                    .setShadowRadius(0.25f)
                    .setShadowStrength(0.75f)
                    .setInterpolationDuration(8)
                    .setGlowingColor(GlowingColor.RED)
                    .setVisibility(Visibility.PERMISSION_REQUIRED)
                    .setVisibilityDistance(42)
                    .setLinkedNpcName("shopkeeper");

            TextHologramData loaded = (TextHologramData) fixture.roundTrip(sign);
            expect(loaded.getLocation()).toEqual(location);
            expect(loaded.getText()).toEqual(sign.getText());
            expect(loaded.getLineWidth()).toEqual(145);
            expect(loaded.getBackground()).toEqual(sign.getBackground());
            expect(loaded.getTextAlignment()).toEqual(TextDisplay.TextAlignment.RIGHT);
            expect(loaded.hasTextShadow()).toBe(true);
            expect(loaded.isSeeThrough()).toBe(true);
            expect(loaded.getTextUpdateInterval()).toEqual(35);
            expect(loaded.getTextOpacity()).toEqual((byte) 200);
            expect(loaded.getBillboard()).toEqual(Display.Billboard.FIXED);
            expect(loaded.getScale()).toEqual(sign.getScale());
            expect(loaded.getTranslation()).toEqual(sign.getTranslation());
            expect(loaded.getBrightness()).toEqual(sign.getBrightness());
            expect(loaded.getShadowRadius()).toEqual(0.25f);
            expect(loaded.getShadowStrength()).toEqual(0.75f);
            expect(loaded.getInterpolationDuration()).toEqual(8);
            expect(loaded.getGlowingColor()).toEqual(GlowingColor.RED);
            expect(loaded.getVisibility()).toEqual(Visibility.PERMISSION_REQUIRED);
            expect(loaded.getVisibilityDistance()).toEqual(42);
            expect(loaded.getLinkedNpcName()).toEqual("shopkeeper");
        }
    }

    @FPTest(name = "Item stacks retain their amount, enchantments and custom metadata")
    public void testItemHologramRoundTrip(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            NamespacedKey key = new NamespacedKey("fancyholograms", "ticket_id");
            ItemStack tickets = new ItemStack(Material.PAPER, 7);
            tickets.addUnsafeEnchantment(Enchantment.UNBREAKING, 2);
            tickets.editMeta(meta -> {
                meta.displayName(Component.text("Admission ticket"));
                meta.lore(List.of(Component.text("Front row")));
                meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, "row-a");
            });
            ItemHologramData item = new ItemHologramData("tickets", player.getLocation()).setItemStack(tickets);

            ItemHologramData loaded = (ItemHologramData) fixture.roundTrip(item);
            ItemStack stack = loaded.getItemStack();
            expect(stack.getType()).toEqual(Material.PAPER);
            expect(stack.getAmount()).toEqual(7);
            expect(stack.getEnchantments()).toEqual(tickets.getEnchantments());
            expect(stack.getItemMeta().displayName()).toEqual(tickets.getItemMeta().displayName());
            expect(stack.getItemMeta().lore()).toEqual(tickets.getItemMeta().lore());
            expect(stack.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING)).toEqual("row-a");
        }
    }

    @FPTest(name = "Block material and state properties survive a JSON round trip")
    public void testBlockHologramRoundTrip(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            BlockHologramData stairs = new BlockHologramData("stairs", player.getLocation());
            stairs.setBlockData(Bukkit.createBlockData("minecraft:oak_stairs[facing=west,half=top,shape=inner_left,waterlogged=true]"));

            BlockHologramData loaded = (BlockHologramData) fixture.roundTrip(stairs);
            expect(loaded.getBlock()).toEqual(Material.OAK_STAIRS);
            expect(loaded.getBlockStateProperties()).toEqual(stairs.getBlockStateProperties());
            expect(loaded.getBlockData().getAsString()).toEqual(stairs.getBlockData().getAsString());
        }
    }

    @FPTest(name = "An unloaded world keeps its name, coordinates and rotation")
    public void testUnloadedWorld(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            String worldName = "fh-test-" + UUID.randomUUID();
            Location location = new Location(null, 12_345_678.125, 65.75, -9_876_543.25, 115.5f, -30.25f);
            TextHologramData data = new TextHologramData("offline", location);
            data.setWorldName(worldName);

            HologramData loaded = fixture.roundTrip(data);
            expect(loaded.getWorldName()).toEqual(worldName);
            expect(loaded.getLocation().getWorld()).toBeNull();
            expect(loaded.getLocation()).toEqual(location);
        }
    }

    @FPTest(name = "Updating one grouped hologram preserves the other records")
    public void testGroupedHologramUpdate(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData first = new TextHologramData("first", player.getLocation()).setText(List.of("before"));
            TextHologramData second = new TextHologramData("second", player.getLocation()).setText(List.of("unchanged"));
            first.setFilePath("group");
            second.setFilePath("group");
            second.setGlowingColor(GlowingColor.RED);
            fixture.storage.saveBatchStrict(List.of(first, second));

            TextHologramData edited = (TextHologramData) fixture.load("first");
            edited.setLine(0, "after");
            fixture.storage.saveBatchStrict(List.of(edited));

            expect(fixture.names()).toEqual(List.of("first", "second"));
            TextHologramData updated = (TextHologramData) fixture.load("first");
            TextHologramData untouched = (TextHologramData) fixture.load("second");
            expect(updated.getFilePath()).toEqual("group");
            expect(updated.getText()).toEqual(List.of("after"));
            expect(untouched.getFilePath()).toEqual("group");
            expect(untouched.getText()).toEqual(List.of("unchanged"));
            expect(untouched.getGlowingColor()).toEqual(GlowingColor.RED);
        }
    }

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

    @FPTest(name = "Saving a stale batch cannot recreate a deleted hologram")
    public void testSaveAfterDeletion(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData deleted = new TextHologramData("deleted", player.getLocation());
            TextHologramData kept = new TextHologramData("kept", player.getLocation());
            List<HologramData> pending = List.of(deleted, kept);
            fixture.storage.saveBatchStrict(pending);

            expect(fixture.storage.delete(deleted)).toBe(true);
            fixture.storage.saveBatchStrict(pending);
            expect(Files.notExists(fixture.directory.resolve("deleted.json"))).toBe(true);
            expect(fixture.names()).toEqual(List.of("kept"));
        }
    }

    @FPTest(name = "A new hologram can reuse a deleted name without being overwritten by a stale save")
    public void testRecreateDeletedHologram(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData original = new TextHologramData("sign", player.getLocation()).setText(List.of("old"));
            fixture.storage.saveBatchStrict(List.of(original));
            expect(fixture.storage.delete(original)).toBe(true);

            TextHologramData replacement = new TextHologramData("sign", player.getLocation()).setText(List.of("new"));
            fixture.storage.saveBatchStrict(List.of(replacement));
            fixture.storage.saveBatchStrict(List.of(original));
            expect(fixture.names()).toEqual(List.of("sign"));
            TextHologramData loaded = (TextHologramData) fixture.load("sign");
            expect(loaded.getText()).toEqual(List.of("new"));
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
            expect(((DisplayHologramData) loaded).getInterpolationDuration()).toEqual(DisplayHologramData.DEFAULT_INTERPOLATION_DURATION);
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

    @FPTest(name = "Duplicate names are rejected within a group and across different files")
    public void testDuplicateHologramNames(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData sign = new TextHologramData("sign", player.getLocation());
            fixture.storage.saveBatchStrict(List.of(sign));
            Path file = fixture.directory.resolve("sign.json");
            String original = Files.readString(file);
            JsonObject entry = JsonParser.parseString(original).getAsJsonArray().get(0).getAsJsonObject();
            fixture.expectRejectedDocument(sign, "[" + entry + "," + entry + "]");

            Files.writeString(file, original);
            Path copy = Files.copy(file, fixture.directory.resolve("other.json"));
            fixture.expectLoadFailure();
            expect(Files.readString(file)).toEqual(original);
            expect(Files.readString(copy)).toEqual(original);
        }
    }

    @FPTest(name = "Invalid hologram fields and malformed group members cannot be overwritten")
    public void testInvalidHologramData(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData sign = new TextHologramData("sign", player.getLocation());
            fixture.storage.saveBatchStrict(List.of(sign));
            String original = Files.readString(fixture.directory.resolve("sign.json"));
            JsonObject valid = JsonParser.parseString(original).getAsJsonArray().get(0).getAsJsonObject();

            JsonObject missingLocation = valid.deepCopy();
            missingLocation.getAsJsonObject("hologram_data").remove("location");
            fixture.expectRejectedDocument(sign, "[" + missingLocation + "]");

            JsonObject invalidType = valid.deepCopy();
            invalidType.getAsJsonObject("hologram_data").addProperty("type", "UNKNOWN");
            fixture.expectRejectedDocument(sign, "[" + invalidType + "]");

            JsonObject missingText = valid.deepCopy();
            missingText.remove("text_data");
            fixture.expectRejectedDocument(sign, "[" + missingText + "]");
            fixture.expectRejectedDocument(sign, "[" + valid + ",null]");
            fixture.expectRejectedDocument(sign, "[" + valid + ",{}]");
        }
    }

    @FPTest(name = "Strict loading and saving reject truncated JSON without overwriting it")
    public void testMalformedDocument(Player player) throws IOException {
        try (Fixture fixture = new Fixture()) {
            TextHologramData data = new TextHologramData("broken", player.getLocation());
            fixture.expectRejectedDocument(data, "[{");
        }
    }

    private static final class Fixture implements AutoCloseable {
        private final Path directory;
        private final JsonStorage storage;

        private Fixture() throws IOException {
            directory = Files.createTempDirectory("fh-storage-test-");
            storage = new JsonStorage(directory.toFile());
        }

        private HologramData roundTrip(HologramData data) throws IOException {
            storage.saveBatchStrict(List.of(data));
            List<HologramData> loaded = List.copyOf(new JsonStorage(directory.toFile()).loadAllStrict());
            expect(loaded.size()).toEqual(1);
            HologramData result = loaded.getFirst();
            expect(result.getName()).toEqual(data.getName());
            expect(result.getType()).toEqual(data.getType());
            expect(result.getFilePath()).toEqual(data.getFilePath());
            return result;
        }

        private HologramData load(String name) throws IOException {
            return storage.loadAllStrict().stream()
                    .filter(data -> data.getName().equals(name))
                    .findFirst().orElseThrow();
        }

        private List<String> names() throws IOException {
            return storage.loadAllStrict().stream().map(HologramData::getName).sorted().toList();
        }

        private void expectLoadFailure() {
            try {
                storage.loadAllStrict();
                throw new AssertionError("Strict load accepted invalid hologram data");
            } catch (IOException expected) {
                // Strict loading must fail before returning any records.
            }
        }

        private void expectRejectedDocument(HologramData data, String content) throws IOException {
            Path file = directory.resolve(data.getFilePath() + ".json");
            Files.writeString(file, content);
            expectLoadFailure();
            expect(Files.readString(file)).toEqual(content);
            try {
                storage.saveBatchStrict(List.of(data));
                throw new AssertionError("Strict save accepted invalid hologram data");
            } catch (IOException expected) {
                expect(Files.readString(file)).toEqual(content);
            }
        }

        @Override
        public void close() throws IOException {
            FileUtils.deleteDirectory(directory);
        }
    }
}
