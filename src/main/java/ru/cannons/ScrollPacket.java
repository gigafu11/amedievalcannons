package ru.cannons;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Клиент сообщает серверу: игрок покрутил колесо над пушкой. */
public record ScrollPacket(BlockPos pos, int steps) {
    public static void encode(ScrollPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos);
        buf.writeInt(packet.steps);
    }

    public static ScrollPacket decode(FriendlyByteBuf buf) {
        return new ScrollPacket(buf.readBlockPos(), buf.readInt());
    }

    public static void handle(ScrollPacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null
                    && player.distanceToSqr(packet.pos.getCenter()) < 144
                    && player.level().isLoaded(packet.pos)
                    && player.level().getBlockEntity(packet.pos) instanceof CannonBlockEntity cannon) {
                cannon.changeRange(Mth.clamp(packet.steps, -5, 5));
            }
        });
        context.get().setPacketHandled(true);
    }
}
