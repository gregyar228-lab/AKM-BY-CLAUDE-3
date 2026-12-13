package com.akmmod.client;

import com.akmmod.AkmMod;
import com.akmmod.item.AkmItem;
import com.akmmod.network.AimPacket;
import com.akmmod.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Right mouse button (hold) = aim (zoom, slower, steadier). Left mouse button (hold) = fire. */
@Mod.EventBusSubscriber(modid = AkmMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class AimEvents {
    private static boolean sentAiming;
    private static boolean sentFire;

    private static boolean holdingRifle(Minecraft mc) {
        return mc.player != null && mc.player.getMainHandItem().getItem() instanceof AkmItem;
    }

    private static boolean rawDown(Minecraft mc, KeyMapping mapping) {
        long window = mc.getWindow().getWindow();
        InputConstants.Key key = mapping.getKey();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return InputConstants.isKeyDown(window, key.getValue());
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (event.phase == TickEvent.Phase.START) {
            // Runs before the game handles the keys.
            if (holdingRifle(mc)) {
                boolean reloading = AkmItem.isReloading(player.getMainHandItem());
                boolean rmb = mc.screen == null && rawDown(mc, mc.options.keyUse);   // aim
                boolean lmb = mc.screen == null && rawDown(mc, mc.options.keyAttack); // fire
                AkmClientState.aiming = rmb && !reloading;
                // Swallow the vanilla clicks: no digging, no placing, no "use" by the real RMB.
                while (mc.options.keyAttack.consumeClick()) {
                    // swallow
                }
                while (mc.options.keyUse.consumeClick()) {
                    // swallow
                }
                mc.options.keyAttack.setDown(false);
                // LMB is turned into a held "use": the game keeps the automatic fire going while it is down.
                boolean fire = lmb && !reloading;
                mc.options.keyUse.setDown(fire);
                // an empty magazine clicks once per press, not every tick
                if (fire && !player.isUsingItem() && mc.gameMode != null
                        && (!sentFire || AkmItem.getAmmo(player.getMainHandItem()) > 0)) {
                    mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
                }
                sentFire = fire;
                if (AkmClientState.aiming && player.isSprinting()) {
                    player.setSprinting(false);
                }
            } else {
                AkmClientState.aiming = false;
            }
            return;
        }
        AkmClientState.tick();
        if (AkmClientState.aiming != sentAiming) {
            sentAiming = AkmClientState.aiming;
            if (player != null) {
                ModNetwork.CHANNEL.sendToServer(new AimPacket(sentAiming));
            }
        }
    }

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if ((event.isAttack() || event.isUseItem()) && holdingRifle(Minecraft.getInstance())) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov() || !holdingRifle(Minecraft.getInstance())) {
            return;
        }
        float aim = AkmClientState.aim((float) event.getPartialTick());
        event.setFOV(event.getFOV() * (1.0F - 0.45F * aim));
    }

    @SubscribeEvent
    public static void onMovement(MovementInputUpdateEvent event) {
        if (AkmClientState.aim > 0.5F) {
            event.getInput().forwardImpulse *= 0.5F;
            event.getInput().leftImpulse *= 0.5F;
        }
    }

    @SubscribeEvent
    public static void onCrosshair(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay() == VanillaGuiOverlay.CROSSHAIR.type() && holdingRifle(Minecraft.getInstance())
                && AkmClientState.aim > 0.3F) {
            event.setCanceled(true);
        }
    }
}
