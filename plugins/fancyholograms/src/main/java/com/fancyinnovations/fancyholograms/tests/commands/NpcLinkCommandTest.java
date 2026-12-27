package com.fancyinnovations.fancyholograms.tests.commands;

import com.fancyinnovations.fancyholograms.api.data.TextHologramData;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.fancyinnovations.fancyholograms.commands.hologram.edit.LinkWithNpcCMD;
import com.fancyinnovations.fancyholograms.commands.hologram.edit.UnlinkWithNpcCMD;
import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import com.fancyinnovations.fancyholograms.tests.mocks.HologramMock;
import com.fancyinnovations.fancyholograms.tests.mocks.TestPlayer;
import de.oliver.fancylib.translations.Translator;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class NpcLinkCommandTest {

    private final Translator translator = FancyHologramsPlugin.get().getTranslator();
    private TestPlayer viewer;
    private BukkitCommandActor actor;
    private Hologram hologram;
    private boolean enabled = true;
    private final Map<String, String> names = Map.of("guide", "Guide", "trader", "Trader");
    private final List<String> lookups = new ArrayList<>();
    private final List<Hologram> synced = new ArrayList<>();
    private final List<String> restored = new ArrayList<>();

    private final LinkWithNpcCMD linkCommand = new LinkWithNpcCMD() {
        @Override
        protected boolean isFancyNpcsEnabled() {
            return enabled;
        }

        @Override
        protected String findNpcName(String name) {
            lookups.add(name);
            return names.get(name);
        }

        @Override
        protected void syncHologram(Hologram hologram) {
            synced.add(hologram);
        }
    };

    private final UnlinkWithNpcCMD unlinkCommand = new UnlinkWithNpcCMD() {
        @Override
        protected boolean isFancyNpcsEnabled() {
            return enabled;
        }

        @Override
        protected void restoreDisplayName(String name) {
            restored.add(name);
        }
    };

    @FPBeforeEach
    public void setUp(Player player) {
        viewer = new TestPlayer(player);
        actor = viewer.actor();
        TextHologramData data = new TextHologramData(UUID.randomUUID().toString(), player.getLocation());
        data.setPersistent(false);
        hologram = new HologramMock(data);
    }

    @FPTest(name = "Link stores the NPC's canonical name and syncs the hologram once")
    public void testLinkWithNpc(Player player) {
        linkCommand.link(actor, hologram, "missing");
        expect(hologram.getData().getLinkedNpcName()).toBeNull();
        expect(synced.isEmpty()).toBe(true);
        Component missing = translator.translate("commands.hologram.edit.link_with_npc.npc_not_found")
                .withPrefix().replace("name", "missing").buildComponent();
        expect(viewer.messages().getLast()).toEqual(missing);

        linkCommand.link(actor, hologram, "guide");
        expect(hologram.getData().getLinkedNpcName()).toEqual("Guide");
        expect(synced).toEqual(List.of(hologram));

        linkCommand.link(actor, hologram, "trader");
        expect(hologram.getData().getLinkedNpcName()).toEqual("Guide");
        expect(synced).toEqual(List.of(hologram));
        expect(lookups).toEqual(List.of("missing", "guide"));
    }

    @FPTest(name = "Unlink clears the link and restores the NPC's name only once")
    public void testUnlinkWithNpc(Player player) {
        hologram.getData().setLinkedNpcName("Guide");

        unlinkCommand.unlink(actor, hologram);
        expect(hologram.getData().getLinkedNpcName()).toBeNull();
        expect(restored).toEqual(List.of("Guide"));

        unlinkCommand.unlink(actor, hologram);
        expect(restored).toEqual(List.of("Guide"));
        Component notLinked = translator.translate("commands.hologram.edit.unlink_with_npc.not_linked")
                .withPrefix().replace("hologram", hologram.getData().getName()).buildComponent();
        expect(viewer.messages().getLast()).toEqual(notLinked);
    }

    @FPTest(name = "Disabled FancyNpcs leaves both linked and unlinked holograms untouched")
    public void testNpcCommandsWithoutFancyNpcs(Player player) {
        enabled = false;

        linkCommand.link(actor, hologram, "Guide");
        expect(hologram.getData().getLinkedNpcName()).toBeNull();
        hologram.getData().setLinkedNpcName("Guide");
        unlinkCommand.unlink(actor, hologram);
        expect(hologram.getData().getLinkedNpcName()).toEqual("Guide");
        expect(lookups.isEmpty()).toBe(true);
        expect(synced.isEmpty()).toBe(true);
        expect(restored.isEmpty()).toBe(true);

        Component disabled = translator.translate("commands.hologram.edit.link_with_npc.fancynpcs_not_installed")
                .withPrefix().buildComponent();
        expect(viewer.messages()).toEqual(List.of(disabled, disabled));
    }
}
