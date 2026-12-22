package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.entity.Player;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;

public class ChanceAction extends PlayerNpcAction {

    public ChanceAction() {
        super("chance", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 1);
        double chance = number(args[0]);
        require(chance >= 0 && chance <= 100, "Chance must be between 0 and 100");

        return (context, player) -> {
            if (ThreadLocalRandom.current().nextDouble(100) >= chance) {
                context.fail();
            }
        };
    }
}
