package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class NeedDistanceAction extends PlayerNpcAction {

    public NeedDistanceAction() {
        super("need_distance", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 1);
        double distance = positiveNumber(args[0]);

        return (context, player) -> {
            Location npcLocation = context.getNpc().getData().getLocation();
            Location playerLocation = player.getLocation();

            boolean withinDistance = npcLocation != null
                    && npcLocation.getWorld() == playerLocation.getWorld()
                    && npcLocation.distanceSquared(playerLocation) <= distance * distance;

            checkCondition(context, player, withinDistance);
        };
    }
}
