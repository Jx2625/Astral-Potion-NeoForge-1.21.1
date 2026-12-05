package com.muyu.potion.compat;

import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Sable（机械动力航空学的物理引擎）可选兼容层。
 *
 * 目标：判断玩家当前是否处在某个子维度（SubLevel）的作用范围内。
 *
 * 设计说明：
 * - 这里**不**直接 import Sable 的类，全部通过反射解析，所以：
 *   1. 没装 Sable 时本模组照常工作，不会 NoClassDefFoundError；
 *   2. 构建时不需要给 Sable 添加编译依赖；
 *   3. Sable 的内部实现/包名变化时只会降级（返回 false）而不是崩溃。
 * - 用的都是 Sable 的公开 API：{@code Sable.HELPER.getAllIntersecting(Level, BoundingBox3dc)}，
 *   返回与给定世界坐标 AABB 相交的所有子维度。{@code SubLevel.boundingBox()} 是已按
 *   当前 pose 变换后的全局（世界坐标）包围盒，所以这个查询是世界空间的。
 * - 之所以不用 {@code Sable.HELPER.getContaining(Entity)}：那个方法看的是实体所在的
 *   <b>plot 区块</b>（plotyard 在 x/z 10000 区块开外），玩家站在船上时并不在 plot 里，
 *   对“玩家附近有没有船”这个判断没有意义。
 */
public final class SableCompat {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Sable 是否可用（解析成功）。 */
    private static boolean resolved;
    private static boolean available;

    /** Sable.HELPER 单例，ActiveSableCompanion。 */
    private static Object helper;
    /** Sable.HELPER.getAllIntersecting(Level, BoundingBox3dc) */
    private static Method getAllIntersecting;
    /** BoundingBox3d(AABB) 构造器 */
    private static Constructor<?> boundingBoxConstructor;

    private SableCompat() {
    }

    /**
     * @param player 要检查的玩家
     * @param motion 本次 move 的位移（用于把查询盒向移动方向拉伸，避免高速飞向船体时“差一 tick”）
     * @return 玩家附近/即将进入的范围内是否存在 Sable 子维度
     */
    public static boolean isInsideSubLevel(final Player player, final Vec3 motion) {
        ensureResolved();
        if (!available) {
            return false;
        }

        final AABB sweep = player.getBoundingBox().expandTowards(motion).inflate(0.75);
        try {
            final Object box = boundingBoxConstructor.newInstance(sweep);
            final Iterable<?> intersecting = (Iterable<?>) getAllIntersecting.invoke(helper, player.level(), box);
            return intersecting.iterator().hasNext();
        } catch (final Throwable t) {
            // 版本变化/反射失败：本次会话直接降级，避免每 tick 刷异常
            available = false;
            getAllIntersecting = null;
            LOGGER.warn("[Astral Potion] Sable 兼容已降级（无法查询子维度），灵息将不再穿透航空学结构。", t);
            return false;
        }
    }

    private static void ensureResolved() {
        if (resolved) {
            return;
        }
        resolved = true;

        try {
            final Class<?> sableClass = Class.forName("dev.ryanhcode.sable.Sable");
            final Field helperField = sableClass.getField("HELPER");
            helper = helperField.get(null);

            final Class<?> boundsInterface = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3dc");
            final Class<?> boundsClass = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3d");
            boundingBoxConstructor = boundsClass.getConstructor(AABB.class);
            getAllIntersecting = helper.getClass().getMethod("getAllIntersecting", Level.class, boundsInterface);

            available = helper != null && boundingBoxConstructor != null && getAllIntersecting != null;
        } catch (final Throwable t) {
            available = false;
            LOGGER.info("[Astral Potion] 未检测到可用的 Sable，跳过航空学穿墙兼容。");
        }
    }
}
