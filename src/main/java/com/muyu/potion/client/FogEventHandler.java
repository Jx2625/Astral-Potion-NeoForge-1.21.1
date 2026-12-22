package com.muyu.potion.client;

import com.muyu.potion.SpectreEffect;
import com.muyu.potion.AnimusEffect;
import com.muyu.config.ClientConfig;
import com.muyu.config.ClientConfig.AstralVisionMode;
import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

/**
 * 雾效渲染事件处理器
 */
@OnlyIn(Dist.CLIENT)
public class FogEventHandler {

    /** 过渡速度：被挡时 4 tick 收缩到位，离开后 20 tick 恢复正常 */
    private static final float SHRINK_STEP = 0.25F;
    private static final float GROW_STEP = 0.05F;

    /** 0 = 原版雾效，1 = 被方块遮挡时的目标雾效；按 tick 平滑过渡 */
    private float astral$blend = 0.0F;
    private int astral$lastEntityId = Integer.MIN_VALUE;
    private Object astral$lastLevel = null;
    private AstralVisionMode astral$lastMode = null;

    @SubscribeEvent
    public void onRenderFog(ViewportEvent.RenderFog event) {
        Camera camera = event.getCamera();
        Entity entity = camera.getEntity();

        if (!(entity instanceof LivingEntity livingEntity) || !spectre$renderShadowPhase(livingEntity)) {
            astral$reset();
            return;
        }

        AstralVisionMode mode = ClientConfig.ASTRAL_VISION_MODE.get();

        // 切换模式/实体/维度时重置过渡，避免残留上一段状态的雾距
        if (mode != astral$lastMode
                || entity.getId() != astral$lastEntityId
                || livingEntity.level() != astral$lastLevel) {
            astral$blend = 0.0F;
            astral$lastMode = mode;
            astral$lastEntityId = entity.getId();
            astral$lastLevel = livingEntity.level();
        }

        // SPECTATOR 模式：完全禁用雾效（原设计，水下/岩浆雾也一并禁用）
        if (mode == AstralVisionMode.SPECTATOR) {
            astral$blend = 0.0F;
            event.setNearPlaneDistance(Float.MAX_VALUE);
            event.setFarPlaneDistance(Float.MAX_VALUE);
            event.setCanceled(true);
            return;
        }

        boolean lock = spectre$getViewBlockingState(livingEntity) != null;
        astral$blend = lock
                ? Math.min(1.0F, astral$blend + SHRINK_STEP)
                : Math.max(0.0F, astral$blend - GROW_STEP);

        if (astral$blend <= 0.0F) {
            // 完全交还原版雾效
            return;
        }

        // FADE 目标：较宽的雾（8/32）；VANILLA 目标：黑屏 + 雾收缩（9/12）
        final float targetNear = mode == AstralVisionMode.FADE ? 8.0F : 9.0F;
        final float targetFar = mode == AstralVisionMode.FADE ? 32.0F : 12.0F;

        event.setNearPlaneDistance(Mth.lerp(astral$blend, event.getNearPlaneDistance(), targetNear));
        event.setFarPlaneDistance(Mth.lerp(astral$blend, event.getFarPlaneDistance(), targetFar));
        event.setCanceled(true);
    }

    private void astral$reset() {
        astral$blend = 0.0F;
        astral$lastEntityId = Integer.MIN_VALUE;
        astral$lastLevel = null;
        astral$lastMode = null;
    }

    private boolean spectre$renderShadowPhase(LivingEntity entity) {
        return entity.hasEffect(SpectreEffect.SPECTRE)
                || entity.hasEffect(AnimusEffect.ANIMUS);
    }

    @Nullable
    private BlockState spectre$getViewBlockingState(LivingEntity player) {
        BlockPos.MutableBlockPos mutableBlockPos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 8; ++i) {
            double d = player.getX() + (double)(((float)((i) % 2) - 0.5f) * player.getBbWidth() * 0.8f);
            double e = player.getEyeY() + (double)(((float)((i >> 1) % 2) - 0.5f) * 0.1f);
            double f = player.getZ() + (double)(((float)((i >> 2) % 2) - 0.5f) * player.getBbWidth() * 0.8f);
            mutableBlockPos.set(d, e, f);
            BlockState blockState = player.level().getBlockState(mutableBlockPos);
            if (blockState.getRenderShape() == RenderShape.INVISIBLE
                    || !blockState.isViewBlocking(player.level(), mutableBlockPos)) {
                continue;
            }
            return blockState;
        }
        return null;
    }
}
