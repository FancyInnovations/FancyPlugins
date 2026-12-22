package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class FeedAction extends PlayerNpcAction {

    public FeedAction() {
        super("feed", false);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 0, 1);
        int amount = args.length == 1 ? positiveInt(args[0]) : 20;

        return (context, player) -> {
            player.setFoodLevel((int) Math.min(20L, (long) player.getFoodLevel() + amount));

            if (args.length == 0) {
                player.setSaturation(20);
            }
        };
    }
}
