package com.akmmod.network;

import com.akmmod.item.AkmItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: "the player pressed the reload key". Carries no data. */
public class ReloadPacket {
    public ReloadPacket() {
    }

    public static void encode(ReloadPacket message, FriendlyByteBuf buffer) {
    }

    public static ReloadPacket decode(FriendlyByteBuf buffer) {
        return new ReloadPacket();
    }

    public static void handle(ReloadPacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer sender = context.getSender();
            if (sender != null) {
                ItemStack stack = sender.getMainHandItem();
                if (stack.getItem() instanceof AkmItem akm) {
                    akm.startReload(sender, stack);
                }
            }
        });
        context.setPacketHandled(true);
    }
}
