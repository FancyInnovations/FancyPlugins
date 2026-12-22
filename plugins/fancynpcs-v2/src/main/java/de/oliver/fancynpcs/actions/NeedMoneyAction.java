package de.oliver.fancynpcs.actions;

import org.bukkit.entity.Player;

public class NeedMoneyAction extends VaultMoneyAction {

    public NeedMoneyAction() {
        super("need_money");
    }

    @Override
    protected boolean perform(Player player, double amount) {
        return VaultEconomy.has(player, amount);
    }
}
