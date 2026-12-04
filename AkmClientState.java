package com.akmmod.client;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

/** Client-only animation state of the rifle (aim blend, recoil kick). */
public class AkmClientState {
    public static float aim;
    public static float prevAim;
    public static float kick;
    public static float prevKick;
    public static boolean aiming;

    public static void tick() {
        prevAim = aim;
        prevKick = kick;
        aim = Mth.clamp(aim + (aiming ? 0.25F : -0.2F), 0.0F, 1.0F);
        kick = Math.max(0.0F, kick - 0.18F);
    }

    public static float aim(float partial) {
        float v = Mth.lerp(partial, prevAim, aim);
        return v * v * (3.0F - 2.0F * v);
    }

    public static float kick(float partial) {
        return Mth.lerp(partial, prevKick, kick);
    }

    /** Called on the shooter's client for every shot. */
    public static void onShot(Player player) {
        kick = 1.0F;
        RandomSource random = player.level().random;
        float factor = aiming ? 0.6F : 1.0F;
        float kickUp = (0.8F + random.nextFloat() * 0.5F) * factor;
        float kickSide = (random.nextFloat() - 0.5F) * 0.8F * factor;
        player.setXRot(Mth.clamp(player.getXRot() - kickUp, -90.0F, 90.0F));
        player.setYRot(player.getYRot() + kickSide);
    }

    public static void reset() {
        aim = prevAim = kick = prevKick = 0.0F;
        aiming = false;
    }
}
