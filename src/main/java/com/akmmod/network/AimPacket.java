package com.akmmod.network;

import com.akmmod.item.AkmItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: "I started / stopped aiming". */
public class AimPacket {
    private final boolean aiming;

    public AimPacket(boolean aiming) {
        this.aiming = aiming;
    }

    public static void encode(AimPacket message, FriendlyByteBuf buffer) {
        buffer.writeBoolean(message.aiming);
    }

    public static AimPacket decode(FriendlyByteBuf buffer) {
        return new AimPacket(buffer.readBoolean());
    }

    public static void handle(AimPacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer sender = context.getSender();
            if (sender != null) {
                boolean ok = message.aiming && sender.getMainHandItem().getItem() instanceof AkmItem;
                AimTracker.set(sender, ok);
            }
        });
        context.setPacketHandled(true);
    }
}
