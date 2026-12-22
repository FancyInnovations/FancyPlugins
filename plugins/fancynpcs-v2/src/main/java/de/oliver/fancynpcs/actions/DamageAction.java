package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class DamageAction extends PlayerNpcAction {

    public DamageAction() {
        super("damage", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 1);
        double amount = positiveNumber(args[0]);

        return (context, player) -> player.damage(amount);
    }
}
