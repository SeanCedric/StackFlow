// StackFlow
// Copyright (c) 2026 Blue Lobster / SeanCedric
// Licensed under the MIT License.
// Original source: https://github.com/SeanCedric/StackFlow

package net.sedric.stackflow;

import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.sedric.stackflow.client.ItemClassificationDatabase;
import net.sedric.stackflow.client.ItemRuleExporter;
import net.sedric.stackflow.client.StackFlowKeyMappings;
import org.slf4j.Logger;

@Mod(StackFlowMod.MOD_ID)
public class StackFlowMod {
    public static final String MOD_ID = "stackflow";
    public static final String MINECRAFT_BASELINE_VERSION = "1.20.1";
    public static final String MINECRAFT_VERSION_SERIES = "1.20.x";
    public static final Logger LOGGER = LogUtils.getLogger();

    public StackFlowMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        modEventBus.addListener(this::commonSetup);

        MinecraftForge.EVENT_BUS.register(this);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {

    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {

    }

    @Mod.EventBusSubscriber(modid = MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                ItemRuleExporter.exportIfNeeded();
                ItemClassificationDatabase.reload();
            });
            LOGGER.debug("StackFlow client setup complete");
        }

        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            StackFlowKeyMappings.register(event);
        }
    }
}
