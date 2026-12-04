package com.akmmod.client;

import com.akmmod.AkmMod;
import com.akmmod.item.AkmItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * First-person view of the rifle: the vanilla hand rendering is replaced by our own,
 * with hip pose, aiming, recoil, sprint, walk sway, reload and two hands.
 * All positions are in camera space: +X right, +Y up, -Z forward.
 */
@Mod.EventBusSubscriber(modid = AkmMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class FirstPersonEvents {

    // ---- TUNING: gun position (hip / aiming) ----
    private static final float HIP_X = 0.50F, HIP_Y = -0.50F, HIP_Z = -0.72F;
    private static final float ADS_X = 0.07F, ADS_Y = -0.38F, ADS_Z = -0.60F;
    // ---- TUNING: arms relative to the gun ----
    private static final float RIGHT_DX = 0.08F, RIGHT_DY = -0.08F, RIGHT_DZ = 0.0F;
    private static final float LEFT_DX = -0.14F, LEFT_DY = -0.06F, LEFT_DZ = -0.36F;

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof AkmItem)) {
            return;
        }
        // The rifle uses both hands, so nothing is drawn for the off hand either.
        event.setCanceled(true);
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) {
            return;
        }

        float pt = event.getPartialTick();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffer = event.getMultiBufferSource();
        int light = event.getPackedLight();

        float aim = AkmClientState.aim(pt);
        float kick = AkmClientState.kick(pt);
        float equip = event.getEquipProgress();

        float sprint = player.isSprinting() && aim < 0.05F ? 1.0F : 0.0F;
        float reload = 0.0F;
        if (AkmItem.isReloading(held)) {
            int left = held.getOrCreateTag().getInt("Reload");
            float progress = 1.0F - Mth.clamp(left / 40.0F, 0.0F, 1.0F);
            reload = Mth.sin(progress * (float) Math.PI);
        }

        float walk = Mth.lerp(pt, player.walkDistO, player.walkDist);
        float bob = Mth.lerp(pt, player.oBob, player.bob);
        float swayScale = 1.0F - aim * 0.9F;
        float swayX = Mth.sin(walk * (float) Math.PI) * bob * 0.05F * swayScale;
        float swayY = -Math.abs(Mth.cos(walk * (float) Math.PI)) * bob * 0.05F * swayScale;
        float breath = Mth.sin((player.tickCount + pt) * 0.07F) * 0.003F * swayScale;

        float x = Mth.lerp(aim, HIP_X, ADS_X) + swayX;
        float y = Mth.lerp(aim, HIP_Y, ADS_Y) + swayY + breath + (equip - 1.0F) * 0.6F;
        float z = Mth.lerp(aim, HIP_Z, ADS_Z);

        // recoil: the gun slides back and the muzzle climbs
        z += kick * (0.06F - 0.03F * aim);
        float pitch = kick * (4.0F - 2.0F * aim);

        // sprint: gun lowered and turned inwards
        x -= sprint * 0.10F;
        y -= sprint * 0.12F;
        float yaw = sprint * 25.0F;
        pitch += sprint * -15.0F;

        // reload: gun drops and tilts, the left hand leaves the foregrip
        y -= reload * 0.28F;
        pitch += reload * -25.0F;
        float roll = reload * 20.0F;

        // --- gun ---
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        mc.getItemRenderer().renderStatic(player, held, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, false,
                pose, buffer, mc.level, light, OverlayTexture.NO_OVERLAY, player.getId());
        pose.popPose();

        // --- arms (follow the gun) ---
        PlayerRenderer renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(player);
        renderArm(pose, buffer, light, player, renderer, true,
                x + RIGHT_DX, y + RIGHT_DY, z + RIGHT_DZ, yaw, pitch, roll, x, y, z);
        renderArm(pose, buffer, light, player, renderer, false,
                x + LEFT_DX, y + LEFT_DY + reload * 0.10F, z + LEFT_DZ + reload * 0.10F, yaw, pitch, roll, x, y, z);
    }

    private static void renderArm(PoseStack pose, MultiBufferSource buffer, int light, LocalPlayer player,
                                  PlayerRenderer renderer, boolean right, float ax, float ay, float az,
                                  float yaw, float pitch, float roll, float gx, float gy, float gz) {
        float f = right ? 1.0F : -1.0F;
        pose.pushPose();
        // rotate the whole arm position around the gun origin so it moves with the gun
        pose.translate(gx, gy, gz);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.translate(ax - gx, ay - gy, az - gz);
        // same chain as vanilla "renderPlayerArm" with swing = 0
        pose.mulPose(Axis.YP.rotationDegrees(f * 45.0F));
        pose.translate(f * -1.0F, 3.6F, 3.5F);
        pose.mulPose(Axis.ZP.rotationDegrees(f * 120.0F));
        pose.mulPose(Axis.XP.rotationDegrees(200.0F));
        pose.mulPose(Axis.YP.rotationDegrees(f * -135.0F));
        pose.translate(f * 5.6F, 0.0F, 0.0F);
        if (right) {
            renderer.renderRightHand(pose, buffer, light, player);
        } else {
            renderer.renderLeftHand(pose, buffer, light, player);
        }
        pose.popPose();
    }
}
