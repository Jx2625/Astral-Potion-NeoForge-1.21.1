package com.muyu.potion.mixin.compat;

import com.muyu.potion.AnimusEffect;
import com.muyu.potion.compat.SableCompat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 兼容 Mixin：让灵息效果穿过 Sable 物理结构（航空学子维度）。
 *
 * 【当前策略】只在“玩家处于子维度作用范围内”时设置 noPhysics。
 * - 原版维度（主世界/下界/末地）：不碰 noPhysics，全部交给 BlockStateBaseMixin，
 *   因此 OMIT_SPECTRE 黑名单（基岩等）重新生效；
 * - Sable 子维度内：noPhysics = true，穿透航空学结构（子维度内黑名单暂不生效）。
 *
 * 【为什么还是 noPhysics】Sable 2.x 的 SubLevelEntityCollision 完全不读 noPhysics，
 * 真正生效的是原版 Entity.move 的 noPhysics 分支（整段跳过 collide）。Sable 的公开 API
 * 没有“实体-子维度碰撞开关”，所以子维度内只能沿用这个总开关。
 *
 * 【检测方式】Sable.HELPER.getAllIntersecting(level, 玩家AABB) 非空即视为在子维度范围内。
 * 详见 {@link SableCompat}（纯反射，无编译依赖；没装 Sable 时自动降级）。
 *
 * 【范围限定】只有灵息效果会穿过 Sable 物理结构；魂体效果不穿透。
 */
@Mixin(Entity.class)
public abstract class SableEntityCollisionMixin {

    @Inject(
            method = "move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",
            at = @At("HEAD")
    )
    private void astral$applyNoclipForSubLevels(final MoverType type, final Vec3 pos, final CallbackInfo ci) {
        if (!((Object) this instanceof Player player)) {
            return;
        }

        // 旁观者模式由原版维持 noPhysics = true，不覆盖
        if (player.isSpectator()) {
            return;
        }

        final boolean hasAnimus = player.hasEffect(AnimusEffect.ANIMUS);

        // 只在“灵息 + 处于子维度范围内”时打开 noPhysics，不去写 false：
        // - 原版 Player#tick 开头每 tick 都会执行 noPhysics = isSpectator()，离开子维度或效果结束后
        //   由原版自动复位，不需要我们清；
        // - 这样也不会覆盖其他模组设置的 noPhysics（穿墙/幽灵类效果）。
        if (hasAnimus && SableCompat.isInsideSubLevel(player, pos)) {
            player.noPhysics = true;
        }
    }
}
