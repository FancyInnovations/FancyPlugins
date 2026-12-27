package de.oliver.fancynpcs.tests.commands;

import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.NpcManager;
import de.oliver.fancynpcs.commands.lampCommands.npc.SelectCMD;
import de.oliver.plugintests.annotations.FPAfterEach;
import de.oliver.plugintests.annotations.FPBeforeEach;
import de.oliver.plugintests.annotations.FPTest;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

import static de.oliver.plugintests.Expectable.expect;

public class LampCommandTest {

    private static final NpcManager NPC_MANAGER = FancyNpcsPlugin.get().getNpcManager();

    private final String npcName = "test-" + UUID.randomUUID().toString().substring(0, 8);
    private Npc createdNpc;

    @FPBeforeEach
    public void setUp(Player player) {
        expect(player.performCommand("npc create " + npcName)).toBe(true);
        createdNpc = NPC_MANAGER.getNpc(npcName);
        expect(createdNpc).toBeDefined();
    }

    @FPAfterEach
    public void tearDown(Player player) {
        if (createdNpc != null) {
            NPC_MANAGER.removeNpc(createdNpc);
        }
    }

    @FPTest(name = "Lamp selects newly created NPCs and resolves .selected until removal")
    public void editSelectedNpc(Player player) {
        expect(SelectCMD.getSelectedNpc(player)).toBe(createdNpc);

        expect(player.performCommand("npc edit .selected scale 1.5")).toBe(true);
        expect(createdNpc.getData().getScale()).toEqual(1.5f);

        expect(player.performCommand("npc remove .selected")).toBe(true);
        expect(NPC_MANAGER.getNpc(npcName)).toBeNull();
        createdNpc = null;
        expect(SelectCMD.getSelectedNpc(player)).toBeNull();
    }

    @FPTest(name = "Lamp suggests selectors and edits for the selected NPC")
    public void suggestSelectedNpcEdits(Player player) {
        Command command = Bukkit.getCommandMap().getCommand("npc");
        expect(command).toBeDefined();
        List<String> root = command.tabComplete(player, "npc", new String[]{""});
        expect(root.containsAll(List.of("create", "edit", "select", "teleport"))).toBe(true);
        expect(root.contains("scale")).toBe(false);
        List<String> targets = command.tabComplete(player, "npc", new String[]{"edit", ""});
        expect(targets.containsAll(List.of(".selected", ".nearest", npcName))).toBe(true);
        List<String> edits = command.tabComplete(player, "npc", new String[]{"edit", ".selected", ""});
        expect(edits.containsAll(List.of("action", "equipment", "scale"))).toBe(true);
    }

    @FPTest(name = "Lamp can rotate a selected NPC one axis at a time")
    public void rotateSelectedNpc(Player player) {
        expect(player.performCommand("npc edit .selected rotate 60 15")).toBe(true);
        expect(player.performCommand("npc edit .selected rotation yaw 90")).toBe(true);
        expect(createdNpc.getData().getLocation().getYaw()).toEqual(90f);
        expect(createdNpc.getData().getLocation().getPitch()).toEqual(15f);
        expect(player.performCommand("npc edit .selected rotation pitch 30")).toBe(true);
        expect(createdNpc.getData().getLocation().getYaw()).toEqual(90f);
        expect(createdNpc.getData().getLocation().getPitch()).toEqual(30f);
    }

    @FPTest(name = "Lamp can switch between the nearest NPC and a named NPC")
    public void selectNearestNpc(Player player) {
        String otherName = npcName + "-far";
        expect(player.performCommand("npc create " + otherName)).toBe(true);
        Npc other = NPC_MANAGER.getNpc(otherName);
        expect(other).toBeDefined();
        try {
            other.getData().setLocation(player.getLocation().add(5, 0, 0));
            expect(SelectCMD.getSelectedNpc(player)).toBe(other);
            expect(player.performCommand("npc select .nearest")).toBe(true);
            expect(SelectCMD.getSelectedNpc(player)).toBe(createdNpc);

            expect(player.performCommand("npc select " + otherName)).toBe(true);
            expect(SelectCMD.getSelectedNpc(player)).toBe(other);

            World otherWorld = Bukkit.getWorlds().stream().filter(world -> world != player.getWorld()).findFirst().orElse(null);
            if (otherWorld != null) {
                createdNpc.getData().getLocation().setWorld(otherWorld);
                expect(player.performCommand("npc select " + npcName)).toBe(true);
                expect(SelectCMD.getSelectedNpc(player)).toBe(createdNpc);
                expect(player.performCommand("npc select .nearest")).toBe(true);
                expect(SelectCMD.getSelectedNpc(player)).toBe(other);
            }
        } finally {
            NPC_MANAGER.removeNpc(other);
        }
    }
}
