package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import de.oliver.fancynpcs.api.events.NpcModifyEvent;
import de.oliver.fancynpcs.api.utils.NpcEquipmentSlot;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.function.BiConsumer;

public class SetNpcEquipmentAction extends PlayerNpcAction {

    public SetNpcEquipmentAction() {
        super("set_npc_equipment", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 2, 2);
        NpcEquipmentSlot slot = NpcEquipmentSlot.parse(args[0]);
        require(slot != null, "Invalid equipment slot: " + args[0]);

        Material material = args[1].equalsIgnoreCase("air") || args[1].equalsIgnoreCase("minecraft:air")
                ? Material.AIR
                : material(args[1]);

        return (context, player) -> {
            Npc npc = context.getNpc();
            ItemStack item = new ItemStack(material);

            if (!new NpcModifyEvent(npc, NpcModifyEvent.NpcModification.EQUIPMENT, new Object[]{slot, item}, player).callEvent()) {
                context.fail();
                return;
            }

            npc.getData().addEquipment(slot, item);
            npc.updateForAll();
        };
    }
}
