package com.akmmod.client;

import com.akmmod.AkmMod;
import com.akmmod.item.AkmItem;
import com.akmmod.network.AimPacket;
import com.akmmod.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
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

/** Left mouse button = aim (zoom, slower, steadier). Right mouse button = fire (vanilla "use"). */
@Mod.EventBusSubscriber(modid = AkmMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class AimEvents {
    private static boolean sentAiming;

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
            // Runs before the game handles the keys: the attack key never attacks or digs with the rifle.
            if (holdingRifle(mc)) {
                AkmClientState.aiming = mc.screen == null && rawDown(mc, mc.options.keyAttack)
                        && !AkmItem.isReloading(player.getMainHandItem());
                mc.options.keyAttack.setDown(false);
                while (mc.options.keyAttack.consumeClick()) {
                    // swallow
                }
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
        if (event.isAttack() && holdingRifle(Minecraft.getInstance())) {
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
