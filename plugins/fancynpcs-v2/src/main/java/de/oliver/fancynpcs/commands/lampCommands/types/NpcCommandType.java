package de.oliver.fancynpcs.commands.lampCommands.types;

import de.oliver.fancynpcs.FancyNpcs;
import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.NpcManager;
import de.oliver.fancynpcs.commands.lampCommands.npc.SelectCMD;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import revxrsal.commands.autocomplete.SuggestionProvider;
import revxrsal.commands.bukkit.actor.BukkitCommandActor;
import revxrsal.commands.node.ExecutionContext;
import revxrsal.commands.parameter.ParameterType;
import revxrsal.commands.stream.MutableStringStream;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class NpcCommandType implements ParameterType<BukkitCommandActor, Npc> {

    public static final NpcCommandType INSTANCE = new NpcCommandType();

    private NpcCommandType() {
    }

    private static boolean isUuid(String value) {
        try {
            UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    private static @Nullable UUID requiredCreator(BukkitCommandActor actor) {
        return FancyNpcs.PLAYER_NPCS_FEATURE_FLAG.isEnabled() && actor.isPlayer()
                ? actor.requirePlayer().getUniqueId() : null;
    }

    private static boolean matchesCreator(Npc npc, @Nullable UUID creator) {
        return creator == null || creator.equals(npc.getData().getCreator());
    }

    private static @Nullable Npc nearestNpc(NpcManager manager, Player player, @Nullable UUID creator) {
        Location origin = player.getLocation();
        Npc nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (Npc npc : manager.getAllNpcs()) {
            if (!matchesCreator(npc, creator)) {
                continue;
            }

            Location location = npc.getData().getLocation();
            if (location == null || !location.isWorldLoaded() || location.getWorld() != origin.getWorld()) {
                continue;
            }

            double distance = location.distanceSquared(origin);
            if (distance < nearestDistance) {
                nearest = npc;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    @Override
    public Npc parse(@NotNull MutableStringStream input, @NotNull ExecutionContext<BukkitCommandActor> context) {
        String value = input.readString();
        NpcManager manager = FancyNpcs.getInstance().getNpcManager();
        UUID creator = requiredCreator(context.actor());

        if (value.equalsIgnoreCase(".selected")) {
            Npc selected = SelectCMD.getSelectedNpc(context.actor().requirePlayer());
            if (selected == null || !matchesCreator(selected, creator)) {
                throw new FancyNpcsParameterException("npc_select_missing", value);
            }
            return selected;
        }

        if (value.equalsIgnoreCase(".nearest")) {
            Npc nearest = nearestNpc(manager, context.actor().requirePlayer(), creator);
            if (nearest == null) {
                throw new FancyNpcsParameterException("npc_nearest_missing", value);
            }
            return nearest;
        }

        Npc npc;
        if (creator != null) {
            npc = manager.getNpc(value, creator);
        } else {
            npc = isUuid(value) ? manager.getNpcById(value) : manager.getNpc(value);
        }

        if (npc == null) {
            throw new FancyNpcsParameterException("command_invalid_npc", value);
        }
        return npc;
    }

    @Override
    public SuggestionProvider<BukkitCommandActor> defaultSuggestions() {
        return context -> {
            UUID creator = requiredCreator(context.actor());
            List<String> names = new ArrayList<>();
            if (context.actor().isPlayer()) {
                names.add(".selected");
                names.add(".nearest");
            }

            for (Npc npc : FancyNpcs.getInstance().getNpcManager().getAllNpcs()) {
                if (matchesCreator(npc, creator)) {
                    names.add(npc.getData().getName());
                }
            }
            return names;
        };
    }
}
