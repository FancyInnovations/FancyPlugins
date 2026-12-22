package de.oliver.fancynpcs.actions;

import org.bukkit.entity.Player;

public class GiveMoneyAction extends VaultMoneyAction {

    public GiveMoneyAction() {
        super("give_money");
    }

    @Override
    protected boolean perform(Player player, double amount) {
        return VaultEconomy.deposit(player, amount);
    }
}
