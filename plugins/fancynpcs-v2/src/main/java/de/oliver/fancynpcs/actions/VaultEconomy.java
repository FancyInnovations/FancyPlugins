package de.oliver.fancynpcs.actions;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class VaultEconomy {

    private static Economy provider() {
        RegisteredServiceProvider<Economy> registration = Bukkit.getServicesManager().getRegistration(Economy.class);

        if (registration == null) {
            throw new IllegalStateException("No Vault economy provider is registered");
        }

        return registration.getProvider();
    }

    public static boolean has(Player player, double amount) {
        return provider().has(player, amount);
    }

    public static boolean withdraw(Player player, double amount) {
        Economy economy = provider();

        return economy.has(player, amount) && economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    public static boolean deposit(Player player, double amount) {
        return provider().depositPlayer(player, amount).transactionSuccess();
    }
}
