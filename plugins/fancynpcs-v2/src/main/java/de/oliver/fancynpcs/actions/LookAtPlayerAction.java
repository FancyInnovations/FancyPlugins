package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;

public class LookAtPlayerAction extends PlayerNpcAction {

    public LookAtPlayerAction() {
        super("look_at_player", false);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 0, 1);
        boolean showForAll = allViewers(args, 0);

        return (context, player) -> {
            Npc npc = context.getNpc();
            Location npcLocation = npc.getData().getLocation().clone();
            require(npcLocation.getWorld() == player.getWorld(), "NPC is in another world");

            npcLocation.add(0, npc.getEyeHeight() * npc.getData().getScale(), 0);
            npcLocation.setDirection(player.getEyeLocation().subtract(npcLocation).toVector());

            if (showForAll) {
                Bukkit.getOnlinePlayers().stream()
                        .filter(npc::isShownFor)
                        .forEach(viewer -> npc.lookAt(viewer, npcLocation));
            } else if (npc.isShownFor(player)) {
                npc.lookAt(player, npcLocation);
            }
        };
    }
}
