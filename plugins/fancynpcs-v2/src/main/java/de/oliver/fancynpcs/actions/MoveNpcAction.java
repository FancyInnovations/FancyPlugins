package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import de.oliver.fancynpcs.api.events.NpcModifyEvent;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class MoveNpcAction extends PlayerNpcAction {

    public MoveNpcAction() {
        super("move_npc", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        ActionLocation destination = ActionLocation.parse(value);

        return (context, player) -> {
            Npc npc = context.getNpc();
            Location oldLocation = npc.getData().getLocation();
            Location newLocation = destination.resolve(oldLocation);

            if (!new NpcModifyEvent(npc, NpcModifyEvent.NpcModification.LOCATION, newLocation, player).callEvent()) {
                context.fail();
                return;
            }

            boolean worldChanged = oldLocation.getWorld() != newLocation.getWorld();
            if (worldChanged) {
                npc.removeForAll();
            }

            npc.getData().setLocation(newLocation);

            if (worldChanged) {
                npc.create();
            } else {
                npc.updateForAll();
            }

            npc.checkAndUpdateVisibilityForAll();
        };
    }
}
