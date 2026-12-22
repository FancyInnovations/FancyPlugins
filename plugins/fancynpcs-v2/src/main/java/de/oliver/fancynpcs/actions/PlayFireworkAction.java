package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.FancyNpcs;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

public class PlayFireworkAction extends PlayerNpcAction implements Listener {

    private final NamespacedKey key = new NamespacedKey(FancyNpcs.getInstance(), "cosmetic_firework");

    public PlayFireworkAction() {
        super("play_firework", false);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 0, 4);
        String origin = args.length >= 1 ? args[0] : "npc";
        require(origin.equalsIgnoreCase("npc") || origin.equalsIgnoreCase("player"), "Expected npc or player");

        NamedTextColor namedColor = args.length >= 2
                ? NamedTextColor.NAMES.value(args[1].toLowerCase(Locale.ROOT))
                : NamedTextColor.WHITE;
        require(namedColor != null, "Invalid firework color");
        Color color = Color.fromRGB(namedColor.value());

        FireworkEffect.Type shape = args.length >= 3 ? enumValue(FireworkEffect.Type.class, args[2]) : FireworkEffect.Type.BURST;
        int power = args.length >= 4 ? Integer.parseInt(args[3]) : 1;
        require(power >= 0 && power <= 127, "Invalid firework power");

        return (context, player) -> {
            Location location = origin.equalsIgnoreCase("player")
                    ? player.getLocation()
                    : context.getNpc().getData().getLocation().clone();

            CompletableFuture<Void> future = new CompletableFuture<>();
            Runnable spawn = () -> {
                if (context.hasFailed() || future.isCancelled()) {
                    future.cancel(false);
                    return;
                }

                try {
                    location.getWorld().spawn(location, Firework.class, firework -> {
                        firework.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);

                        FireworkMeta meta = firework.getFireworkMeta();
                        meta.addEffect(FireworkEffect.builder()
                                .withColor(color)
                                .with(shape)
                                .build());
                        meta.setPower(power);

                        firework.setFireworkMeta(meta);
                    });

                    future.complete(null);
                } catch (RuntimeException e) {
                    future.completeExceptionally(e);
                }
            };

            if (Bukkit.isOwnedByCurrentRegion(location)) {
                spawn.run();
            } else {
                Bukkit.getRegionScheduler().execute(FancyNpcs.getInstance(), location, spawn);
            }

            context.await(future);
        };
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onFireworkDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Firework firework && firework.getPersistentDataContainer().has(key, PersistentDataType.BYTE)) {
            event.setCancelled(true);
        }
    }
}
