package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class NeedSneakingAction extends PlayerNpcAction {

    public NeedSneakingAction() {
        super("need_sneaking", false);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 0, 1);
        boolean sneaking = args.length == 0 || bool(args[0]);

        return (context, player) -> checkCondition(context, player, player.isSneaking() == sneaking);
    }
}
