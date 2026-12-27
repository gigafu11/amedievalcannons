package ru.cannons;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Клиент сообщает серверу: игрок дёрнул рычаг мортиры. */
public record LeverPacket(BlockPos pos) {
    public static void encode(LeverPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos);
    }

    public static LeverPacket decode(FriendlyByteBuf buf) {
        return new LeverPacket(buf.readBlockPos());
    }

    public static void handle(LeverPacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null && !player.isSpectator()
                    && player.level().isLoaded(packet.pos)
                    && player.level().getBlockEntity(packet.pos) instanceof CannonBlockEntity cannon
                    && cannon.getBlockState().getBlock() instanceof CannonBlock block
                    && block.type.barrels > 1
                    && player.getEyePosition().distanceTo(block.leverPos(packet.pos, cannon)) < 7) {
                block.useLever(player.serverLevel(), packet.pos, player, cannon);
            }
        });
        context.get().setPacketHandled(true);
    }
}
