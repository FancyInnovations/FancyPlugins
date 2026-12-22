package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class TeleportPlayerAction extends PlayerNpcAction {

    public TeleportPlayerAction() {
        super("teleport_player", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        ActionLocation destination = ActionLocation.parse(value);

        return (context, player) -> {
            Location location = destination.resolve(player.getLocation());

            context.await(player.teleportAsync(location).thenAccept(success -> {
                if (!success) {
                    context.fail();
                }
            }));
        };
    }
}
