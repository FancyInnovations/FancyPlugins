package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class NeedExperienceAction extends PlayerNpcAction {

    public NeedExperienceAction() {
        super("need_experience", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 2);
        int amount = positiveInt(args[0]);
        boolean levels = experienceLevels(args);

        return (context, player) -> {
            int currentExperience = levels ? player.getLevel() : player.calculateTotalExperiencePoints();

            checkCondition(context, player, currentExperience >= amount);
        };
    }
}
