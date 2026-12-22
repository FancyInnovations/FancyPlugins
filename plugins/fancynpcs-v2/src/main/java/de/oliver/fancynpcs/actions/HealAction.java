package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class HealAction extends PlayerNpcAction {

    public HealAction() {
        super("heal", false);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 0, 1);
        double amount = args.length == 1 ? positiveNumber(args[0]) : Double.MAX_VALUE;

        return (context, player) -> {
            if (player.isDead()) {
                context.fail();
                return;
            }

            double maxHealth = player.getAttribute(Attribute.MAX_HEALTH).getValue();

            player.setHealth(Math.min(maxHealth, player.getHealth() + amount));
        };
    }
}
