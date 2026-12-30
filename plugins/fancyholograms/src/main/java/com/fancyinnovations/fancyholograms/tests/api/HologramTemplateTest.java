package com.fancyinnovations.fancyholograms.tests.api;

import com.fancyinnovations.fancyholograms.animation.AnimationSettings;
import com.fancyinnovations.fancyholograms.api.FancyHolograms;
import com.fancyinnovations.fancyholograms.api.data.BlockHologramData;
import com.fancyinnovations.fancyholograms.api.data.HologramData;
import com.fancyinnovations.fancyholograms.api.data.ItemHologramData;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.data.property.Visibility;
import com.fancyinnovations.fancyholograms.api.events.HologramTraitAttachedEvent;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.hologram.animation.AnimatedText;
import com.fancyinnovations.fancyholograms.storage.json.JsonStorage;
import com.fancyinnovations.fancyholograms.template.HologramTemplate;
import com.fancyinnovations.fancyholograms.template.HologramTemplateService;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.trait.builtin.AnimationTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.FileContentTrait;
import com.fancyinnovations.fancyholograms.util.FileUtils;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.oliver.jdb.JDB;
import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.joml.Vector3f;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static de.oliver.plugintests.Expectable.expect;

public class HologramTemplateTest {

    private Path directory;
    private Path folder;
    private HologramTemplateService service;

    @FPBeforeEach
    public void setUp(Player player) throws IOException {
        directory = Files.createTempDirectory("fancyholograms-templates");
        folder = directory.resolve("templates");
        service = new HologramTemplateService(folder.toFile());
        service.load();
    }

    @FPAfterEach
    public void tearDown(Player player) throws IOException {
        if (directory != null) {
            FileUtils.deleteDirectory(directory);
        }
    }

    @FPTest(name = "Test that all built-in templates are installed and valid")
    public void testBuiltInTemplates(Player player) {
        expect(service.load()).toEqual(List.of());
        expect(service.getAll().size()).toBe(14);

        for (HologramTemplate template : service.getAll()) {
            HologramData data = template.createHologramData("Test", player.getLocation());

            expect(data.getName()).toEqual("Test");
            expect(data.getType()).toEqual(template.getType());
            expect(data.getWorldName()).toEqual(player.getWorld().getName());
            expect(template.getDescription().isEmpty()).toBe(false);
            expect(template.getInstructions().isEmpty()).toBe(false);
        }
    }

    @FPTest(name = "Built-in templates move using complete and valid animation settings")
    public void testBuiltInHologramAnimations(Player player) {
        for (HologramTemplate template : service.getAll()) {
            expect(template.getTraits()).toEqual(List.of("animation_trait"));

            AnimationTrait.Configuration config = JDB.GSON.fromJson(
                    template.getTraitConfiguration("animation_trait"), AnimationTrait.Configuration.class);
            expect(config.paused()).toBe(false);
            expect(config.settings().keySet()).toEqual(Set.of(config.preset()));

            // Invalid and unsupported settings would be replaced without a warning
            AnimationSettings settings = config.settings().get(config.preset());
            expect(settings.withDefaults(config.preset().getDefaultSettings())).toEqual(settings);
        }
    }

    @FPTest(name = "Built-in text templates are animated without resizing a visible background")
    public void testBuiltInTextAnimations(Player player) {
        for (HologramTemplate template : service.getAll()) {
            if (!(template.createPreview() instanceof TextHologramData data)) {
                continue;
            }

            List<String> animatedLines = data.getText().stream().filter(AnimatedText::containsAnimation).toList();
            expect(animatedLines.isEmpty()).toBe(false);

            for (String line : animatedLines) {
                AnimatedText text = new AnimatedText(line, player);
                String first = renderPlain(text, 0);
                // Tags with invalid arguments are shown as text
                expect(first.contains("animation")).toBe(false);

                if (data.getBackground() != null && data.getBackground().getAlpha() > 0) {
                    for (long elapsed = 0; elapsed <= 10_000; elapsed += 100) {
                        expect(renderPlain(text, elapsed)).toEqual(first);
                    }
                }
            }
        }
    }

    private String renderPlain(AnimatedText text, long elapsed) {
        return PlainTextComponentSerializer.plainText().serialize(text.render(elapsed));
    }

    @FPTest(name = "The built-in item template contains its item")
    public void testBuiltInItemTemplate(Player player) {
        ItemHologramData data = (ItemHologramData) service.get("rotating_item").orElseThrow().createPreview();
        expect(data.getItemStack()).toEqual(new ItemStack(Material.NETHER_STAR));
        expect(data.getBillboard()).toBe(Display.Billboard.FIXED);
    }

    @FPTest(name = "Test that changed and removed built-in templates are not restored")
    public void testBuiltInTemplatesAreNotOverwritten(Player player) throws IOException {
        Path welcome = folder.resolve("welcome.json");
        String changed = Files.readString(welcome).replace("YOUR SERVER", "Changed");
        Files.writeString(welcome, changed);
        service.remove(service.get("shop").orElseThrow());

        service.load();

        expect(Files.readString(welcome)).toEqual(changed);
        expect(service.get("shop").isPresent()).toBe(false);
        expect(service.getAll().size()).toBe(13);
    }

    @FPTest(name = "Test saving, loading and removing a template")
    public void testSaveLoadRemove(Player player) throws IOException {
        Location location = player.getLocation();
        location.setYaw(90);
        location.setPitch(45);

        TextHologramData original = new TextHologramData("Original", location);
        original.setText(List.of("<red>First", "%player_name%"));
        original.setTextShadow(true);
        original.setLineWidth(160);
        original.setScale(new Vector3f(1, 2, 3));
        original.setInterpolationDuration(8);
        original.setBillboard(Display.Billboard.VERTICAL);
        original.setLinkedNpcName("npc");

        service.save("custom", new HologramMock(original));
        expect(service.exists("custom")).toBe(true);
        expect(service.load()).toEqual(List.of());

        Location target = new Location(player.getWorld(), 10, 20, 30, 1, 2);
        HologramTemplate template = service.get("custom").orElseThrow();
        TextHologramData created = (TextHologramData) template.createHologramData("Created", target);

        expect(created.getName()).toEqual("Created");
        expect(created.getLocation()).toEqual(new Location(player.getWorld(), 10, 20, 30, 90, 45));
        expect(created.getText()).toEqual(original.getText());
        expect(created.hasTextShadow()).toBe(true);
        expect(created.getLineWidth()).toEqual(160);
        expect(created.getScale()).toEqual(new Vector3f(1, 2, 3));
        expect(created.getInterpolationDuration()).toEqual(8);
        expect(created.getBillboard()).toEqual(Display.Billboard.VERTICAL);
        expect(created.getLinkedNpcName()).toBeNull();

        service.remove(template);
        expect(service.exists("custom")).toBe(false);
        service.load();
        expect(service.get("custom").isPresent()).toBe(false);
    }

    @FPTest(name = "Test item and block templates")
    public void testItemAndBlockTemplates(Player player) throws IOException {
        ItemHologramData item = new ItemHologramData("Item", player.getLocation());
        item.setItemStack(new ItemStack(Material.DIAMOND_SWORD));
        BlockHologramData block = new BlockHologramData("Block", player.getLocation());
        block.setBlock(Material.GOLD_BLOCK);

        service.save("item", new HologramMock(item));
        service.save("block", new HologramMock(block));
        expect(service.load()).toEqual(List.of());

        ItemHologramData createdItem = (ItemHologramData) service.get("item").orElseThrow().createHologramData("A", player.getLocation());
        BlockHologramData createdBlock = (BlockHologramData) service.get("block").orElseThrow().createHologramData("B", player.getLocation());

        expect(createdItem.getItemStack()).toEqual(item.getItemStack());
        expect(createdBlock.getBlock()).toEqual(Material.GOLD_BLOCK);
    }

    @FPTest(name = "A saved template keeps the rotation and omits the original name, position, world and NPC")
    public void testSavedTemplateProperties(Player player) throws IOException {
        Location location = new Location(player.getWorld(), 10, 20, 30, 90, 45);
        TextHologramData original = new TextHologramData("source", location);
        original.setLinkedNpcName("shopkeeper");
        service.save("sign", new HologramMock(original));

        String json = Files.readString(folder.resolve("sign.json"));
        JsonObject data = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("hologram_data");
        expect(data.has("name")).toBe(false);
        expect(data.has("world_name")).toBe(false);
        expect(data.has("linked_npc_name")).toBe(false);
        expect(data.getAsJsonObject("location").keySet()).toEqual(Set.of("yaw", "pitch"));
    }

    @FPTest(name = "Handwritten templates use defaults for missing settings and skip null lines")
    public void testTemplateDefaults(Player player) throws IOException {
        Files.writeString(folder.resolve("notice.json"), """
                {
                  "hologram_data": {"type": "TEXT"},
                  "display_data": {"scale": {"y": 2}},
                  "text_data": {"text": ["First", null, "Second"], "line_width": 0}
                }
                """);
        Files.writeString(folder.resolve("gold.json"), """
                {
                  "hologram_data": {"type": "BLOCK"},
                  "block_data": {"block_material": "GOLD_BLOCK"}
                }
                """);

        expect(service.load()).toEqual(List.of());
        TextHologramData text = (TextHologramData) service.get("notice").orElseThrow().createPreview();
        expect(text.getText()).toEqual(List.of("First", "Second"));
        expect(text.getLineWidth()).toEqual(TextHologramData.DEFAULT_LINE_WIDTH);
        expect(text.getScale()).toEqual(new Vector3f(1, 2, 1));
        expect(text.getBillboard()).toBe(Display.Billboard.CENTER);

        BlockHologramData block = (BlockHologramData) service.get("gold").orElseThrow().createPreview();
        expect(block.getBillboard()).toBe(Display.Billboard.FIXED);
        expect(block.getBlock()).toBe(Material.GOLD_BLOCK);
    }

    @FPTest(name = "A preview keeps manual visibility and exposes trait settings without attaching traits")
    public void testTemplatePreview(Player player) throws IOException {
        Files.writeString(folder.resolve("Tips.json"), """
                {
                  "hologram_data": {"type": "TEXT", "visibility": "MANUAL", "traits": ["file_content_trait"]},
                  "text_data": {"text": ["Tip"]},
                  "template_data": {
                    "instructions": ["Set the file path", null],
                    "trait_data": {"file_content_trait": {"refreshInterval": 500}}
                  }
                }
                """);

        expect(service.load()).toEqual(List.of());
        HologramTemplate template = service.get("tips").orElseThrow();
        HologramData preview = template.createPreview();
        expect(preview.getName()).toEqual("Tips");
        expect(preview.getLocation().getWorld()).toBeNull();
        expect(preview.getVisibility()).toBe(Visibility.MANUAL);
        expect(preview.getTraitTrait().getTraits().isEmpty()).toBe(true);
        expect(template.getInstructions()).toEqual(List.of("Set the file path"));
        expect(template.getTraits()).toEqual(List.of("file_content_trait"));
        JsonObject config = template.getTraitConfiguration("file_content_trait").getAsJsonObject();
        expect(config.get("refreshInterval").getAsInt()).toEqual(500);
    }

    @FPTest(name = "An unavailable trait is reported without skipping or duplicating the remaining traits")
    public void testAttachTraits(Player player) throws IOException {
        Files.writeString(folder.resolve("board.json"), """
                {
                  "hologram_data": {"type": "TEXT", "traits": ["fh_test_missing_trait", "file_content_trait"]},
                  "text_data": {"text": ["Board"]},
                  "template_data": {"trait_data": {"file_content_trait": {"refreshInterval": 500}}}
                }
                """);
        expect(service.load()).toEqual(List.of());
        HologramTemplate template = service.get("board").orElseThrow();
        HologramData data = template.createHologramData("board", player.getLocation());
        data.setPersistent(false);
        Hologram hologram = new HologramMock(data);

        expect(data.getTraitTrait().isTraitAttached(FileContentTrait.class)).toBe(false);
        expect(service.attachTraits(template, hologram)).toEqual(List.of("fh_test_missing_trait"));
        FileContentTrait trait = data.getTraitTrait().getTrait(FileContentTrait.class);
        expect(trait).toBeDefined();
        Path settings = directory.resolve("traits/file_content_trait/board.json");
        JsonObject configuration = JsonParser.parseString(Files.readString(settings)).getAsJsonObject();
        expect(configuration.get("refreshInterval").getAsInt()).toEqual(500);

        String edited = "{\"refreshInterval\": 1000}";
        Files.writeString(settings, edited);
        service.attachTraits(template, hologram);
        expect(data.getTraitTrait().getTraits()).toEqual(List.of(trait));
        expect(Files.readString(settings)).toEqual(edited);
    }

    @FPTest(name = "Cancelling a template trait attachment leaves no settings file")
    public void testCancelledTraitAttachment(Player player) throws IOException {
        Files.writeString(folder.resolve("notice.json"), """
                {
                  "hologram_data": {"type": "TEXT", "traits": ["file_content_trait"]},
                  "text_data": {"text": ["Notice"]},
                  "template_data": {"trait_data": {"file_content_trait": {"refreshInterval": 500}}}
                }
                """);
        expect(service.load()).toEqual(List.of());
        HologramTemplate template = service.get("notice").orElseThrow();
        Hologram hologram = new HologramMock(template.createHologramData("notice", player.getLocation()));
        Listener listener = new Listener() {
            @EventHandler
            public void onAttach(HologramTraitAttachedEvent event) {
                if (event.getHologram() == hologram) {
                    event.setCancelled(true);
                }
            }
        };

        try {
            Bukkit.getPluginManager().registerEvents(listener, FancyHolograms.get().getPlugin());
            expect(service.attachTraits(template, hologram)).toEqual(List.of("file_content_trait"));
        } finally {
            HologramTraitAttachedEvent.getHandlerList().unregister(listener);
        }

        expect(Files.exists(directory.resolve("traits/file_content_trait/notice.json"))).toBe(false);
    }

    @FPTest(name = "A failed template trait attachment restores the previous settings")
    public void testFailedTraitAttachment(Player player) throws IOException {
        // The file content trait only supports text holograms.
        Files.writeString(folder.resolve("gold.json"), """
                {
                  "hologram_data": {"type": "BLOCK", "traits": ["file_content_trait"]},
                  "block_data": {"block_material": "GOLD_BLOCK"},
                  "template_data": {"trait_data": {"file_content_trait": {"refreshInterval": 500}}}
                }
                """);
        expect(service.load()).toEqual(List.of());
        HologramTemplate template = service.get("gold").orElseThrow();
        Hologram hologram = new HologramMock(template.createHologramData("gold", player.getLocation()));
        Path settings = directory.resolve("traits/file_content_trait/gold.json");
        Files.createDirectories(settings.getParent());
        String original = "{\"refreshInterval\": 250}";
        Files.writeString(settings, original);

        expect(service.attachTraits(template, hologram)).toEqual(List.of("file_content_trait"));
        expect(Files.readString(settings)).toEqual(original);
    }

    @FPTest(name = "A hologram file can be imported as a template only when it contains one hologram")
    public void testImportHologramFile(Player player) throws IOException {
        JsonStorage storage = new JsonStorage(folder.toFile());
        TextHologramData first = new TextHologramData("first", player.getLocation()).setText(List.of("Hello"));
        first.setFilePath("imported");
        storage.saveBatchStrict(List.of(first));

        expect(service.load()).toEqual(List.of());
        TextHologramData preview = (TextHologramData) service.get("imported").orElseThrow().createPreview();
        expect(preview.getName()).toEqual("imported");
        expect(preview.getText()).toEqual(List.of("Hello"));

        TextHologramData second = new TextHologramData("second", player.getLocation());
        second.setFilePath("imported");
        storage.saveBatchStrict(List.of(second));
        expect(service.load()).toEqual(List.of("imported.json"));
        expect(service.get("imported").isEmpty()).toBe(true);
        expect(service.exists("imported")).toBe(true);
    }

    @FPTest(name = "Test that holograms are independent of their template")
    public void testIndependence(Player player) {
        HologramTemplate template = service.get("welcome").orElseThrow();
        TextHologramData first = (TextHologramData) template.createHologramData("First", player.getLocation());
        TextHologramData second = (TextHologramData) template.createHologramData("Second", player.getLocation());
        List<String> text = List.copyOf(second.getText());

        first.getText().set(0, "Changed");
        first.addLine("New line");
        first.getScale().set(9);

        TextHologramData third = (TextHologramData) template.createHologramData("Third", player.getLocation());
        expect(second.getText()).toEqual(text);
        expect(third.getText()).toEqual(text);
        expect(third.getScale()).toEqual(second.getScale());
    }

    @FPTest(name = "Test that invalid templates are skipped")
    public void testInvalidTemplates(Player player) throws IOException {
        Files.writeString(folder.resolve("broken.json"), "{ \"hologram_data\": ");
        Files.writeString(folder.resolve("empty.json"), "");
        Files.writeString(folder.resolve("no_type.json"), "{ \"hologram_data\": {} }");
        Files.writeString(folder.resolve("invalid id.json"), "{}");
        Files.writeString(folder.resolve("_ignored.json"), "{");
        Files.writeString(folder.resolve(".hidden.json"), "{");

        expect(service.load()).toEqual(List.of("broken.json", "empty.json", "invalid id.json", "no_type.json"));
        expect(service.getAll().size()).toBe(14);
        expect(service.exists("broken")).toBe(true); // must not be overwritten by a new template
    }

    @FPTest(name = "Test that only valid and unused IDs can be saved")
    public void testInvalidIds(Player player) {
        Hologram hologram = new HologramMock(new TextHologramData("Test", player.getLocation()));

        for (String id : List.of("", "../escape", "with space", "with.dot", "_hidden", "welcome", "WELCOME")) {
            boolean rejected = false;
            try {
                service.save(id, hologram);
            } catch (IllegalArgumentException e) {
                rejected = true;
            } catch (IOException e) {
                throw new AssertionError(e);
            }
            expect(rejected).toBe(true);
        }

        expect(service.getAll().size()).toBe(14);
    }
}
