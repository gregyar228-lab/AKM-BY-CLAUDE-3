package com.akmmod.network;

import com.akmmod.AkmMod;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server side: which players are currently aiming down the sights (reported by the client). */
@Mod.EventBusSubscriber(modid = AkmMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class AimTracker {
    private static final Map<UUID, Boolean> AIMING = new ConcurrentHashMap<>();

    public static void set(Player player, boolean aiming) {
        if (aiming) {
            AIMING.put(player.getUUID(), Boolean.TRUE);
        } else {
            AIMING.remove(player.getUUID());
        }
    }

    public static boolean isAiming(Player player) {
        return AIMING.containsKey(player.getUUID());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        AIMING.remove(event.getEntity().getUUID());
    }
}
