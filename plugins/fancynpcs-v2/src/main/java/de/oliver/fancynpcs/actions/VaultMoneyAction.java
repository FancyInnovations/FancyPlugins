package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public abstract class VaultMoneyAction extends PlayerNpcAction {

    protected VaultMoneyAction(String name) {
        super(name, true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 1);
        double amount = positiveNumber(args[0]);

        return (context, player) -> {
            require(Bukkit.getPluginManager().isPluginEnabled("Vault"), "Vault is unavailable");

            checkCondition(context, player, perform(player, amount));
        };
    }

    protected abstract boolean perform(Player player, double amount);
}
