package de.oliver.plugintests.runner;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;

import java.lang.reflect.Proxy;
import java.util.UUID;

final class SimulatedPlayer {

    private SimulatedPlayer() {
    }

    static Player create() {
        Location location = new Location(Bukkit.getWorlds().getFirst(), 0.5, 65, 0.5);
        UUID id = UUID.randomUUID();
        PersistentDataContainer data = new ItemStack(Material.STONE).getItemMeta().getPersistentDataContainer();

        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (player, method, args) -> switch (method.getName()) {
                    case "getName", "toString" -> "PluginTestPlayer";
                    case "getUniqueId" -> id;
                    case "getLocation" -> location.clone();
                    case "getWorld" -> location.getWorld();
                    case "getPersistentDataContainer" -> data;
                    case "getServer" -> Bukkit.getServer();
                    case "performCommand" -> Bukkit.getCommandMap().dispatch((Player) player, (String) args[0]);
                    case "sendMessage" -> null;
                    case "hasPermission", "isOnline", "isConnected" -> true;
                    case "equals" -> player == args[0];
                    case "hashCode" -> id.hashCode();
                    default -> throw new UnsupportedOperationException("Simulated player does not support " + method.getName());
                });
    }
}
