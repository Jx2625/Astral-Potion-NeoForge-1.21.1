package com.muyu.potion;

import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 星灵药水全局事件处理器----现只处理灵息药水的飞行能力
 *
 * noPhysics 的完整生命周期由 SableEntityCollisionMixin 管理；
 * 本类只负责“允许飞行”（mayfly），不强制进入“飞行”（flying）状态，
 * 把“允许飞行 → 飞行”的切换过程留给玩家和原版逻辑，
 * 这样依赖这两步状态的模组（如 YSM）才能正确同步，不会闪烁。
 *
 * 【为什么用 PlayerTickEvent 而不是 EntityTickEvent】
 * NeoForge 的 EntityTickEvent.Pre 只在 Level.tickNonPassenger 里触发，
 * 而服务端玩家是由 ServerGamePacketListenerImpl.tick() -> ServerPlayer.doTick() 单独 tick 的，
 * 不会走 tickNonPassenger，所以 EntityTickEvent 在服务端对玩家根本不触发——
 * 旧实现实际只在客户端改 abilities，服务端不认可，abilities 包会来回覆盖。
 * PlayerTickEvent.Pre 在 Player#tick() 头部触发，客户端和服务端玩家都会经过，
 * 因此这里只处理服务端，让能力变更通过 onUpdateAbilities() 正常同步到客户端。
 *
 * 注册方式：由 AstralPotionMod 构造器显式注册到 NeoForge.EVENT_BUS（不再用 @EventBusSubscriber，
 * 避免同一个类在两条总线/两次注册上重复收到事件）。
 */
public class AstralEventHandler {

    /**
     * 记录“mayfly 是本模组授予的”玩家，避免灵息结束后把其他模组/原版给飞行权限也一并收回。
     */
    private static final Set<UUID> GRANTED_MAYFLY = new HashSet<>();

    @SuppressWarnings("deprecation") // 直接读写 Abilities.mayfly 是 NeoForge 不推荐的写法，
                                     // 但这里需要让 ClientboundPlayerAbilitiesPacket 把 canFly 同步给客户端，
                                     // 其他读取 Abilities 的模组（如 YSM）才能看到“允许飞行”状态。
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre event) {
        final Player player = event.getEntity();

        // 只由服务端修改能力；客户端由服务端同步的 ClientboundPlayerAbilitiesPacket 更新
        if (player.level().isClientSide()) {
            return;
        }

        final boolean hasAnimus = player.hasEffect(AnimusEffect.ANIMUS);
        final UUID uuid = player.getUUID();

        if (hasAnimus) {
            GRANTED_MAYFLY.add(uuid);

            // 只授予“允许飞行”，不碰 flying：让玩家自己双击空格起飞
            if (!player.getAbilities().mayfly) {
                player.getAbilities().mayfly = true;
                player.onUpdateAbilities();
            }
            return;
        }

        // 灵息已经结束，且 mayfly 确实是本模组授予的
        if (!GRANTED_MAYFLY.remove(uuid)) {
            return;
        }

        // 创造/旁观模式的飞行权限不是我们给的，不能收回
        if (player.isCreative() || player.isSpectator()) {
            return;
        }

        if (player.getAbilities().mayfly) {
            player.getAbilities().mayfly = false;
            // 原版 ServerPlayer#doTick 会在 mayFly() 失效时自动把 flying 关掉并同步，
            // 这里提前处理，避免多一 tick 的“无权限飞行”状态
            if (player.getAbilities().flying) {
                player.getAbilities().flying = false;
            }
            player.onUpdateAbilities();
        }
    }
}
