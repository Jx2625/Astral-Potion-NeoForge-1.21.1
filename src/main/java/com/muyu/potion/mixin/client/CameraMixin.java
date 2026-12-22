package com.muyu.potion.mixin.client;

import com.muyu.config.ClientConfig;
import com.muyu.potion.AnimusEffect;
import com.muyu.potion.SpectreEffect;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 修复：魂体/灵息状态下在墙内切换第一/第三人称时，第三人称相机被压到玩家头部的问题。
 *
 * 原版 Camera#getMaxZoom 会从眼睛向后做方块射线检测；眼睛在方块内部时命中距离接近 0，
 * 相机就被拉到玩家头上（切换视角会重新 setup 相机，所以切换瞬间很明显）。
 * 这里在本地玩家带有魂体/灵息且配置开启时跳过方块遮挡缩放，直接返回完整距离。
 * 可在客户端配置 skipCameraBlockZoom 中关闭。
 */
@Mixin(Camera.class)
public class CameraMixin {

    @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
    private void astral$skipBlockZoom(float maxZoom, CallbackInfoReturnable<Float> cir) {
        if (!ClientConfig.SKIP_CAMERA_BLOCK_ZOOM.get()) {
            return;
        }

        final Minecraft minecraft = Minecraft.getInstance();
        final LocalPlayer player = minecraft.player;
        if (player != null && (player.hasEffect(SpectreEffect.SPECTRE) || player.hasEffect(AnimusEffect.ANIMUS))) {
            cir.setReturnValue(maxZoom);
        }
    }
}
