package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class GiveExperienceAction extends PlayerNpcAction {

    public GiveExperienceAction() {
        super("give_experience", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 2);
        int amount = positiveInt(args[0]);
        boolean levels = experienceLevels(args);

        return (context, player) -> {
            if (levels) {
                player.giveExpLevels(amount);
            } else {
                player.giveExp(amount);
            }
        };
    }
}
