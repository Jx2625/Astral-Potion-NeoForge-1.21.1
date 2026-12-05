package com.muyu.potion.client;

import com.muyu.potion.command.AstralCommand;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * 客户端初始化设置
 *
 * 【NeoForge 1.21.1 变更】新增 FogEventHandler 注册
 * 原 FogRendererMixin 因 FogData 不可访问而废弃，
 * 改为使用 ViewportEvent.RenderFog 事件实现雾效控制
 *
 * 【/astral 命令】改为纯客户端命令（RegisterClientCommandsEvent）：
 * 视觉模式是客户端配置，服务端注册的命令在专用服务器上既改不到客户端配置，
 * 也会因为 CLIENT 配置在服务端未加载而报错。
 */
public class ClientSetup {

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(ClientSetup::clientSetup);
        NeoForge.EVENT_BUS.addListener(ClientSetup::registerClientCommands);
    }

    private static void clientSetup(final FMLClientSetupEvent event) {
        NeoForge.EVENT_BUS.register(new CameraEvents());
        NeoForge.EVENT_BUS.register(new FogEventHandler());
    }

    private static void registerClientCommands(final RegisterClientCommandsEvent event) {
        AstralCommand.register(event.getDispatcher());
    }
}
