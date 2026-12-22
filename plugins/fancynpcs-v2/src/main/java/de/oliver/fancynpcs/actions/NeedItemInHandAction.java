package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.function.BiConsumer;

public class NeedItemInHandAction extends PlayerNpcAction {

    public NeedItemInHandAction() {
        super("need_item_in_hand", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 3);
        boolean invertCheck = args[0].startsWith("!");
        Material material = material(invertCheck ? args[0].substring(1) : args[0]);
        int amount = args.length >= 2 ? positiveInt(args[1]) : 1;

        String hand = args.length == 3 ? args[2] : "mainhand";
        require(hand.equalsIgnoreCase("mainhand") || hand.equalsIgnoreCase("offhand"), "Expected mainhand or offhand");

        return (context, player) -> {
            ItemStack item = hand.equalsIgnoreCase("offhand")
                    ? player.getInventory().getItemInOffHand()
                    : player.getInventory().getItemInMainHand();

            boolean matches = item.getType() == material && item.getAmount() >= amount;

            checkCondition(context, player, matches != invertCheck);
        };
    }
}
