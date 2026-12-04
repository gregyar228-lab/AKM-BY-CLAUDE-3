package com.akmmod.client;

import com.akmmod.AkmMod;
import com.akmmod.item.AkmItem;
import com.akmmod.network.ModNetwork;
import com.akmmod.network.ReloadPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AkmMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientForgeEvents {

    /** R: ask the server to reload the rifle in the main hand. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        while (ClientModEvents.RELOAD_KEY.consumeClick()) {
            if (player != null && mc.screen == null && player.getMainHandItem().getItem() instanceof AkmItem) {
                ModNetwork.CHANNEL.sendToServer(new ReloadPacket());
            }
        }
    }

    /**
     * Two-handed hold: while a player has the rifle in the main hand, both arms are raised in the
     * same pose as when holding a crossbow (the model of the rifle is turned to match, see akm.json).
     * This runs after the vanilla arm pose was chosen and before the model is animated.
     */
    @SubscribeEvent
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!(event.getRenderer().getModel() instanceof HumanoidModel<?> model)) {
            return;
        }
        if (!(player.getMainHandItem().getItem() instanceof AkmItem)) {
            return;
        }
        if (player.getMainArm() == HumanoidArm.RIGHT) {
            model.rightArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
        } else {
            model.leftArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
        }
    }

    /** Ammo counter in the bottom right corner while holding the rifle. */
    @SubscribeEvent
    public static void onOverlayPost(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof AkmItem)) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        int width = event.getWindow().getGuiScaledWidth();
        int height = event.getWindow().getGuiScaledHeight();

        int ammo = AkmItem.getAmmo(stack);
        int reserve = AkmItem.countCartridges(player);

        graphics.drawString(mc.font, Component.translatable("hud.akmmod.name"), width - 92, height - 52, 0xFFB0B0B0);
        int color = ammo <= 5 ? 0xFFFF5050 : 0xFFFFFFFF;
        graphics.drawString(mc.font, Component.translatable("hud.akmmod.ammo", ammo, reserve), width - 92, height - 42, color);
        if (AkmItem.isReloading(stack)) {
            graphics.drawString(mc.font, Component.translatable("hud.akmmod.reloading"), width - 92, height - 32, 0xFFFFD040);
        } else if (ammo <= 0) {
            graphics.drawString(mc.font, Component.translatable("hud.akmmod.empty"), width - 92, height - 32, 0xFFFF5050);
        }
    }
}
