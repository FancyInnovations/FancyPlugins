package com.fancyinnovations.fancyholograms.tests.commands;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.api.trait.HologramTraitClass;
import com.fancyinnovations.fancyholograms.commands.traits.InteractionTraitCMD;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import com.fancyinnovations.fancyholograms.trait.builtin.InteractionTrait;
import com.fancyinnovations.fancyholograms.trait.builtin.InteractionTrait.ActionConfig;
import com.fancyinnovations.fancyholograms.trait.builtin.InteractionTrait.Configuration;
import de.oliver.fancylib.translations.message.Message;
import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.NpcData;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.util.List;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class InteractionCommandTest {

    private static final ActionConfig FIRST = new ActionConfig("message", "Welcome");
    private static final ActionConfig SECOND = new ActionConfig("action_bar", "Read more");

    private final InteractionTraitCMD commands = new InteractionTraitCMD() {
        @Override
        protected InteractionTrait getTrait(Hologram hologram) {
            return hologram.getData().getTraitTrait().getTrait(RecordingTrait.class);
        }
    };

    private TestPlayer viewer;
    private BukkitCommandActor actor;
    private Hologram hologram;
    private RecordingTrait trait;

    @FPBeforeEach
    public void setUp(Player player) {
        viewer = new TestPlayer(player);
        actor = viewer.actor();
        TextHologramData data = new TextHologramData("interaction-" + UUID.randomUUID(), player.getLocation());
        data.setPersistent(false);
        hologram = new HologramMock(data);
        trait = new RecordingTrait();
        data.addTrait(trait);
    }

    @FPTest(name = "Interaction info lists the hitbox and numbered actions in order")
    public void testInfo(Player player) {
        prepareActions();
        String hitboxName = "hitbox-" + UUID.randomUUID();
        // The adapter provides the NPC name without creating, registering or spawning an entity.
        NpcData data = new NpcData(hitboxName, viewer.player().getUniqueId(), viewer.player().getLocation());
        trait.testHitbox = FancyNpcsPlugin.get().getNpcAdapter().apply(data);

        commands.info(actor, hologram);

        expect(viewer.messages()).toEqual(List.of(
                message("info.header").buildComponent(),
                message("info.hitbox").replace("hitbox", hitboxName).buildComponent(),
                message("info.actions_header").replace("count", "2").buildComponent(),
                actionEntry(1, FIRST),
                actionEntry(2, SECOND)
        ));
        expect(trait.updates).toEqual(0);
    }

    @FPTest(name = "Updating the interaction hitbox refreshes it once and keeps the configured actions")
    public void testUpdateHitbox(Player player) {
        Configuration original = trait.getConfig();
        commands.updateHitbox(actor, hologram);
        expect(trait.updates).toEqual(1);
        expect(trait.getConfig()).toBe(original);
        expect(viewer.messages()).toEqual(List.of(message("update_hitbox.success").buildComponent()));
    }

    @FPTest(name = "Adding an interaction action preserves the immutable default action")
    public void testAddAction(Player player) {
        Configuration original = trait.getConfig();
        commands.addAction(actor, hologram, SECOND.action(), SECOND.value());
        expect(trait.getConfig().actions()).toEqual(List.of(original.actions().getFirst(), SECOND));
        expect(original.actions().size()).toEqual(1);
        expect(trait.updates).toEqual(1);
    }

    @FPTest(name = "Removing an interaction action accepts one-based indices and rejects out-of-range indices")
    public void testRemoveAction(Player player) {
        Configuration original = prepareActions();
        commands.removeAction(actor, hologram, 0);
        commands.removeAction(actor, hologram, 3);
        expect(trait.getConfig()).toBe(original);
        expect(trait.updates).toEqual(0);
        expect(viewer.messages()).toEqual(List.of(invalidIndex("remove_action", 0), invalidIndex("remove_action", 3)));

        commands.removeAction(actor, hologram, 1);
        expect(trait.getConfig().actions()).toEqual(List.of(SECOND));
        expect(trait.updates).toEqual(1);
    }

    @FPTest(name = "Clearing all interaction actions allows another action to be added")
    public void testClearActions(Player player) {
        prepareActions();
        commands.clearActions(actor, hologram);
        expect(trait.getConfig().actions().isEmpty()).toBe(true);
        expect(trait.updates).toEqual(1);

        commands.addAction(actor, hologram, FIRST.action(), FIRST.value());
        expect(trait.getConfig().actions()).toEqual(List.of(FIRST));
        expect(trait.updates).toEqual(2);
    }

    @FPTest(name = "Setting an interaction action changes only the requested one-based index")
    public void testSetAction(Player player) {
        Configuration original = prepareActions();
        commands.setAction(actor, hologram, 0, "message", "Invalid");
        commands.setAction(actor, hologram, 3, "message", "Invalid");
        expect(trait.getConfig()).toBe(original);
        expect(trait.updates).toEqual(0);
        expect(viewer.messages()).toEqual(List.of(invalidIndex("set_action", 0), invalidIndex("set_action", 3)));

        commands.setAction(actor, hologram, 2, "message", "Updated");
        expect(trait.getConfig().actions()).toEqual(List.of(FIRST, new ActionConfig("message", "Updated")));
        expect(trait.updates).toEqual(1);
    }

    private Configuration prepareActions() {
        trait.setConfig(new Configuration(List.of(FIRST, SECOND)));
        trait.updates = 0;
        return trait.getConfig();
    }

    private Component invalidIndex(String command, int index) {
        return message(command + ".invalid_index")
                .replace("index", String.valueOf(index))
                .replace("min", "1")
                .replace("max", "2")
                .buildComponent();
    }

    private Message message(String key) {
        return FancyHologramsPlugin.get().getTranslator().translate("commands.hologramtrait.interaction." + key)
                .withPrefix()
                .replace("hologram", hologram.getData().getName());
    }

    private Component actionEntry(int index, ActionConfig action) {
        return message("info.actions_entry")
                .replace("index", String.valueOf(index))
                .replace("action", action.action())
                .replace("value", action.value())
                .buildComponent();
    }

    @HologramTraitClass(traitName = "fh_test_interaction")
    private static class RecordingTrait extends InteractionTrait {
        private Npc testHitbox;
        private int updates;

        @Override
        public Npc getHitbox() {
            return testHitbox;
        }

        @Override
        public void updateHitbox() {
            updates++;
        }
    }
}
