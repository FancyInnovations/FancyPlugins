package com.fancyinnovations.fancyholograms.tests.commands;

import com.fancyinnovations.fancyholograms.api.FancyHolograms;
import com.fancyinnovations.fancyholograms.api.HologramRegistry;
import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.hologram.SelectCMD;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import com.fancyinnovations.fancyholograms.util.PluginUtils;
import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.util.List;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class CommandDispatchTest {

    private final HologramRegistry registry = FancyHolograms.get().getRegistry();
    private final String name = UUID.randomUUID().toString();
    private TestPlayer viewer;
    private BukkitCommandActor actor;
    private TextHologramData data;
    private Hologram hologram;

    @FPBeforeEach
    public void setUp(Player player) {
        viewer = new TestPlayer(player);
        actor = viewer.actor();
    }

    @FPAfterEach
    public void tearDown(Player player) {
        if (hologram != null) {
            registry.unregister(hologram);
        }
    }

    @FPTest(name = "The registered edit command checks permissions and parses quoted text for .selected")
    public void testSelectedHologram(Player player) {
        registerHologram();
        viewer.setPermission("fancyholograms.commands.hologram.select", true);
        execute("hologram select " + name);
        expect(SelectCMD.getSelectedHologram(viewer.player()).orElseThrow()).toBe(hologram);

        execute("hologram edit .selected set_line 1 Denied");
        expect(data.getText()).toEqual(List.of("Original"));

        viewer.setPermission("fancyholograms.commands.hologram.edit.set_line", true);
        execute("hologram edit .selected set_line 1 \"Two words\"");
        expect(data.getText()).toEqual(List.of("Two words"));
        execute("hologram edit " + name + " set_line 1 Unquoted text");
        expect(data.getText()).toEqual(List.of("Unquoted text"));
    }

    @FPTest(name = "Only players with permission can see run_tests in debug mode")
    public void testRunTestsCommand(Player player) {
        String input = "fancyholograms run_";
        expect(actor.lamp().autoCompleter().complete(actor, input).contains("run_tests")).toBe(false);

        viewer.setPermission("fancyholograms.commands.fancyholograms.run_tests", true);
        boolean debug = FancyHologramsPlugin.get().getFHConfiguration().isDebugModeEnabled();
        expect(actor.lamp().autoCompleter().complete(actor, input).contains("run_tests")).toBe(debug);
    }

    @FPTest(name = "Animation subcommands are suggested only with the corresponding permission")
    public void testAnimationSuggestions(Player player) {
        registerHologram();
        String input = "hologramtrait animation " + name + " ";
        expect(actor.lamp().autoCompleter().complete(actor, input).isEmpty()).toBe(true);

        List<String> commands = List.of("info", "preset", "duration", "axis", "direction", "height",
                "min_scale", "max_scale", "delay", "pause", "resume");
        for (String command : commands) {
            String permission = "fancyholograms.commands.hologramtrait.animation." + command;
            viewer.setPermission(permission, true);
            expect(actor.lamp().autoCompleter().complete(actor, input)).toEqual(List.of(command));
            viewer.setPermission(permission, false);
        }
    }

    @FPTest(name = "Template subcommands are suggested only with the corresponding permission")
    public void testTemplateSuggestions(Player player) {
        String input = "hologram template ";
        expect(actor.lamp().autoCompleter().complete(actor, input).isEmpty()).toBe(true);

        for (String command : List.of("list", "info", "save", "remove", "reload")) {
            String permission = "fancyholograms.commands.hologram.template." + command;
            viewer.setPermission(permission, true);
            expect(actor.lamp().autoCompleter().complete(actor, input)).toEqual(List.of(command));
            viewer.setPermission(permission, false);
        }
    }

    @FPTest(name = "Template info and remove report the missing template ID")
    public void testMissingTemplate(Player player) {
        viewer.setPermission("fancyholograms.commands.hologram.template.info", true);
        viewer.setPermission("fancyholograms.commands.hologram.template.remove", true);
        execute("hologram template info " + name);
        execute("hologram template remove " + name);

        Component expected = FancyHologramsPlugin.get().getTranslator().translate("common.template.not_found")
                .withPrefix().replace("template", name).buildComponent();
        expect(viewer.messages()).toEqual(List.of(expected, expected));
    }

    @FPTest(name = "Saving a template with an invalid ID is rejected")
    public void testInvalidTemplateId(Player player) {
        registerHologram();
        viewer.setPermission("fancyholograms.commands.hologram.template.save", true);
        execute("hologram template save " + name + " invalid.id");

        Component expected = FancyHologramsPlugin.get().getTranslator()
                .translate("commands.hologram.template.save.invalid_id").withPrefix().buildComponent();
        expect(viewer.messages()).toEqual(List.of(expected));
    }

    @FPTest(name = "Both registered unlink aliases reach the NPC command")
    public void testUnlinkAliases(Player player) {
        registerHologram();
        viewer.setPermission("fancyholograms.commands.hologram.edit.unlink_with_npc", true);
        execute("hologram edit " + name + " unlink_with_npc");
        execute("hologram edit " + name + " unlink_npc");

        String key = PluginUtils.isFancyNpcsEnabled()
                ? "commands.hologram.edit.unlink_with_npc.not_linked"
                : "commands.hologram.edit.link_with_npc.fancynpcs_not_installed";
        Component expected = FancyHologramsPlugin.get().getTranslator().translate(key)
                .withPrefix().replace("hologram", name).buildComponent();
        expect(viewer.messages()).toEqual(List.of(expected, expected));
    }

    private void registerHologram() {
        data = new TextHologramData(name, viewer.player().getLocation());
        data.setText(List.of("Original"));
        data.setPersistent(false);
        hologram = new HologramMock(data);
        expect(registry.register(hologram)).toBe(true);
    }

    private void execute(String command) {
        // Paper's command wrappers require a connected player after server startup.
        actor.lamp().dispatch(actor, command);
    }
}
