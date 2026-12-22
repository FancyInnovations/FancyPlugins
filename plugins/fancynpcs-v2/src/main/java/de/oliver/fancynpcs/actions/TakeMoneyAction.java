package de.oliver.fancynpcs.actions;

import org.bukkit.entity.Player;

public class TakeMoneyAction extends VaultMoneyAction {

    public TakeMoneyAction() {
        super("take_money");
    }

    @Override
    protected boolean perform(Player player, double amount) {
        return VaultEconomy.withdraw(player, amount);
    }
}
