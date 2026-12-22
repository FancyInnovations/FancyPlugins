package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.function.BiConsumer;

public class SpawnParticleAction extends PlayerNpcAction {

    public SpawnParticleAction() {
        super("spawn_particle", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 5);

        NamespacedKey key = NamespacedKey.fromString(args[0].toLowerCase(Locale.ROOT));
        Particle particle = key == null ? null : Registry.PARTICLE_TYPE.get(key);
        require(particle != null, "Invalid particle: " + args[0]);
        require(particle.getDataType() == Void.class, "This particle requires additional data");

        int count = args.length >= 2 ? positiveInt(args[1]) : 10;
        String origin = args.length >= 3 ? args[2] : "npc";
        require(origin.equalsIgnoreCase("npc") || origin.equalsIgnoreCase("player"), "Expected npc or player");

        double spread = args.length >= 4 ? number(args[3]) : 0;
        double speed = args.length >= 5 ? number(args[4]) : 0;
        require(spread >= 0 && speed >= 0, "Spread and speed must be non-negative");

        return (context, player) -> {
            Location location = origin.equalsIgnoreCase("player")
                    ? player.getLocation()
                    : context.getNpc().getData().getLocation();
            require(location != null && location.getWorld() == player.getWorld(), "Particle is in another world");

            player.spawnParticle(particle, location, count, spread, spread, spread, speed);
        };
    }
}
