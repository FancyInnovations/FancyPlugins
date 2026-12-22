package de.oliver.fancynpcs.actions;

import de.oliver.fancynpcs.api.Npc;
import de.oliver.fancynpcs.api.actions.executor.ActionExecutionContext;
import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundAnimatePacket;
import de.oliver.fancysitula.factories.FancySitula;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.function.BiConsumer;

public class AnimateAction extends PlayerNpcAction {

    public AnimateAction() {
        super("animate", true);
    }

    @Override
    protected BiConsumer<ActionExecutionContext, Player> parse(String value) {
        String[] args = arguments(value, 1, 2);

        int animation = switch (args[0].toLowerCase(Locale.ROOT)) {
            case "swing_main_arm" -> FS_ClientboundAnimatePacket.SWING_MAIN_ARM;
            case "swing_offhand" -> FS_ClientboundAnimatePacket.SWING_OFFHAND;
            case "take_damage" -> FS_ClientboundAnimatePacket.TAKE_DAMAGE;
            case "leave_bed" -> FS_ClientboundAnimatePacket.LEAVE_BED;
            case "critical_hit" -> FS_ClientboundAnimatePacket.CRITICAL_HIT;
            case "magic_critical_hit" -> FS_ClientboundAnimatePacket.MAGIC_CRITICAL_HIT;
            default -> throw new IllegalArgumentException("Invalid animation: " + args[0]);
        };

        boolean showForAll = allViewers(args, 1);

        return (context, player) -> {
            Npc npc = context.getNpc();

            if (showForAll) {
                Bukkit.getOnlinePlayers().stream()
                        .filter(npc::isShownFor)
                        .forEach(viewer -> animate(npc, viewer, animation));
            } else if (npc.isShownFor(player)) {
                animate(npc, player, animation);
            }
        };
    }

    private void animate(Npc npc, Player player, int animation) {
        new FS_RealPlayer(player).sendPacket(FancySitula.PACKET_FACTORY.createAnimatePacket(npc.getEntityId(), animation));
    }
}
