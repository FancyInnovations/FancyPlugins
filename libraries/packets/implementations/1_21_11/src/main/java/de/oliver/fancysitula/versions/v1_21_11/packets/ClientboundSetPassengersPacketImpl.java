package de.oliver.fancysitula.versions.v1_21_11.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundSetPassengersPacket;
import de.oliver.fancysitula.versions.v1_21_11.utils.VanillaPlayerAdapter;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public class ClientboundSetPassengersPacketImpl extends FS_ClientboundSetPassengersPacket {

    public ClientboundSetPassengersPacketImpl(int entityId, List<Integer> passengers) {
        super(entityId, passengers);
    }


    @Override
    public ClientboundSetPassengersPacket createPacket() {
        List<Integer> passengerIds = this.passengers;
        // The initial capacity fits a vehicle ID, the count, and two passenger IDs.
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer(16));
        try {
            buf.writeVarInt(entityId);
            buf.writeVarInt(passengerIds.size());
            for (int passengerId : passengerIds) {
                buf.writeVarInt(passengerId);
            }
            return ClientboundSetPassengersPacket.STREAM_CODEC.decode(buf);
        } finally {
            buf.release();
        }
    }

    @Override
    public void sendPacketTo(FS_RealPlayer player) {
        ClientboundSetPassengersPacket packet = createPacket();

        ServerPlayer vanillaPlayer = VanillaPlayerAdapter.asVanilla(player.getBukkitPlayer());
        vanillaPlayer.connection.send(packet);
    }
}
