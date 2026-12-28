package ru.cannons;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Клиент сообщает серверу: игрок нажал ПКМ по пушке или по рычагу. */
public record UsePacket(BlockPos pos, boolean lever) {
    public static void encode(UsePacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos);
        buf.writeBoolean(packet.lever);
    }

    public static UsePacket decode(FriendlyByteBuf buf) {
        return new UsePacket(buf.readBlockPos(), buf.readBoolean());
    }

    public static void handle(UsePacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null && !player.isSpectator()
                    && player.level().isLoaded(packet.pos)
                    && player.level().getBlockEntity(packet.pos) instanceof CannonBlockEntity cannon
                    && cannon.getBlockState().getBlock() instanceof CannonBlock block
                    && block.hitBox(packet.pos).inflate(7).contains(player.getEyePosition())) {
                if (packet.lever && block.type.barrels > 1) {
                    block.useLever(player.serverLevel(), packet.pos, player, cannon);
                } else {
                    block.interact(player.serverLevel(), packet.pos, player, cannon);
                }
            }
        });
        context.get().setPacketHandled(true);
    }
}
