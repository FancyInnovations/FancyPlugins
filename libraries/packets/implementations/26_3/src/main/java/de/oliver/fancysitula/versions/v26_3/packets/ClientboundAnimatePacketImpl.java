package de.oliver.fancysitula.versions.v26_3.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundAnimatePacket;
import de.oliver.fancysitula.versions.v26_3.utils.VanillaPlayerAdapter;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSwingAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;

public class ClientboundAnimatePacketImpl extends FS_ClientboundAnimatePacket {

    public ClientboundAnimatePacketImpl(int entityId, int animationId) {
        super(entityId, animationId);
    }

    @Override
    public Packet<ClientGamePacketListener> createPacket() {
        return switch (animationId) {
            case SWING_MAIN_ARM -> new ClientboundSwingAnimationPacket(entityId, InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            case SWING_OFFHAND -> new ClientboundSwingAnimationPacket(entityId, InteractionHand.OFF_HAND, SwingAnimation.DEFAULT);
            case TAKE_DAMAGE -> new ClientboundHurtAnimationPacket(entityId, 0.0F);
            case LEAVE_BED -> createAnimatePacket(ClientboundAnimatePacket.WAKE_UP);
            case CRITICAL_HIT -> createAnimatePacket(ClientboundAnimatePacket.CRITICAL_HIT);
            case MAGIC_CRITICAL_HIT -> createAnimatePacket(ClientboundAnimatePacket.MAGIC_CRITICAL_HIT);
            default -> throw new IllegalArgumentException("Unknown animation ID " + animationId);
        };
    }

    private ClientboundAnimatePacket createAnimatePacket(int action) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer(VarInt.MAX_VARINT_SIZE + 1));
        try {
            buf.writeVarInt(entityId);
            buf.writeByte(action);
            return ClientboundAnimatePacket.STREAM_CODEC.decode(buf);
        } finally {
            buf.release();
        }
    }

    @Override
    public void sendPacketTo(FS_RealPlayer player) {
        ServerPlayer vanillaPlayer = VanillaPlayerAdapter.asVanilla(player.getBukkitPlayer());
        vanillaPlayer.connection.send(createPacket());
    }
}
