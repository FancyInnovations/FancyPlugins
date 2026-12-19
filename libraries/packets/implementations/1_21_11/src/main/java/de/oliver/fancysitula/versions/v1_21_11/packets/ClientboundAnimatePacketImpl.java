package de.oliver.fancysitula.versions.v1_21_11.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundAnimatePacket;
import de.oliver.fancysitula.versions.v1_21_11.utils.VanillaPlayerAdapter;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.server.level.ServerPlayer;

public class ClientboundAnimatePacketImpl extends FS_ClientboundAnimatePacket {

    public ClientboundAnimatePacketImpl(int entityId, int animationId) {
        super(entityId, animationId);
    }

    @Override
    public ClientboundAnimatePacket createPacket() {
        // The entity ID takes up to five bytes, followed by one action byte.
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer(6));
        try {
            buf.writeVarInt(entityId);
            buf.writeByte(animationId);
            return ClientboundAnimatePacket.STREAM_CODEC.decode(buf);
        } finally {
            buf.release();
        }
    }

    @Override
    public void sendPacketTo(FS_RealPlayer player) {
        ClientboundAnimatePacket packet = createPacket();
        ServerPlayer vanillaPlayer = VanillaPlayerAdapter.asVanilla(player.getBukkitPlayer());
        vanillaPlayer.connection.send(packet);
    }
}
