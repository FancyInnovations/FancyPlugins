package com.fancyinnovations.fancyholograms.tests.mocks;

import com.fancyinnovations.fancyholograms.main.FancyHologramsPlugin;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.permissions.Permission;
import org.bukkit.persistence.PersistentDataContainer;
import revxrsal.commands.Lamp;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Keeps permissions, selection and command messages separate from the player running the tests.
 */
public final class TestPlayer {

    private final UUID id = UUID.randomUUID();
    private final Set<String> permissions = new HashSet<>();
    private final List<Component> messages = new ArrayList<>();
    private final PersistentDataContainer data = new ItemStack(Material.STONE).getItemMeta().getPersistentDataContainer();
    private final Player player;
    private Location location;
    private ItemStack mainHand = new ItemStack(Material.AIR);

    public TestPlayer(Player source) {
        location = source.getLocation().clone();
        PlayerInventory inventory = createInventory();
        player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName", "toString" -> "FHTestPlayer";
                    case "getUniqueId" -> id;
                    case "getLocation" -> location.clone();
                    case "getWorld" -> location.getWorld();
                    case "getInventory" -> inventory;
                    case "teleportAsync" -> {
                        location = ((Location) args[0]).clone();
                        yield CompletableFuture.completedFuture(true);
                    }
                    case "getPersistentDataContainer" -> data;
                    case "hasPermission" -> {
                        String name = args[0] instanceof Permission permission ? permission.getName() : (String) args[0];
                        yield permissions.contains(name);
                    }
                    case "isOnline", "isConnected" -> true;
                    case "sendMessage" -> {
                        Component message = args[0] instanceof String text
                                ? LegacyComponentSerializer.legacySection().deserialize(text)
                                : (Component) args[0];
                        messages.add(message);
                        yield null;
                    }
                    case "hashCode" -> id.hashCode();
                    case "equals" -> proxy == args[0];
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private PlayerInventory createInventory() {
        return (PlayerInventory) Proxy.newProxyInstance(
                PlayerInventory.class.getClassLoader(),
                new Class<?>[]{PlayerInventory.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getItemInMainHand" -> mainHand;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    public Player player() {
        return player;
    }

    public BukkitCommandActor actor() {
        Lamp<BukkitCommandActor> lamp = FancyHologramsPlugin.get().getLamp();
        if (lamp == null) {
            lamp = Lamp.<BukkitCommandActor>builder().build();
        }
        return new TestActor(player, lamp);
    }

    public void setMainHand(ItemStack item) {
        mainHand = item;
    }

    public void setPermission(String permission, boolean value) {
        if (value) {
            permissions.add(permission);
        } else {
            permissions.remove(permission);
        }
    }

    public List<Component> messages() {
        return messages;
    }

    private record TestActor(Player sender, Lamp<BukkitCommandActor> lamp) implements BukkitCommandActor {

        @Override
        public UUID uniqueId() {
            return sender.getUniqueId();
        }

        @Override
        public void reply(ComponentLike message) {
            sender.sendMessage(message.asComponent());
        }

        @Override
        public Optional<Audience> audience() {
            return Optional.of(sender);
        }
    }
}
