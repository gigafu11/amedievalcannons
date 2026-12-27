package ru.cannons;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Сервер сообщает клиенту: рядом выстрелила пушка, потрясти камеру. */
public record ShakePacket(float strength) {
    public static void encode(ShakePacket packet, FriendlyByteBuf buf) {
        buf.writeFloat(packet.strength);
    }

    public static ShakePacket decode(FriendlyByteBuf buf) {
        return new ShakePacket(buf.readFloat());
    }

    public static void handle(ShakePacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> CameraShake.start(packet.strength)));
        context.get().setPacketHandled(true);
    }
}
