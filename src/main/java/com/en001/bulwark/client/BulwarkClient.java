package com.en001.bulwark.client;

import com.en001.bulwark.client.map.FieldMap;
import com.en001.bulwark.client.visual.DistantFields;
import com.en001.bulwark.client.visual.FieldRenderer;
import com.en001.bulwark.client.visual.ShapeClient;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

public final class BulwarkClient {
    private BulwarkClient() {
    }

    private static void clearLevel() {
        com.en001.bulwark.client.screen.ClientScreens.clear();
        ClientCoreCache.clear();
        ClientHullMeshes.clear();
        ClientFields.clear();
        ClientWeather.clear();
        FieldRenderer.clear();
        ShapeClient.clear();
        DistantFields.clear();
        FieldMap.clear();
        ClientShots.clear();
        com.en001.bulwark.client.block.ModuleReactions.clear();
    }

    public static void init(IEventBus modBus) {
        ClientFields.onRemove = be -> {
            if (be instanceof BulwarkGeneratorBlockEntity generator) {
                FieldRenderer.remove(generator);
                ClientWeather.remove(generator.getBlockPos());
            }
        };
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> clearLevel());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.Clone e) -> {
            DistantFields.clear();
            FieldMap.clear();
        });
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (e.getLevel().isClientSide()) {
                clearLevel();
            }
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload e) -> {
            if (e.getLevel() == Minecraft.getInstance().level) {
                ClientCoreCache.unload(e.getChunk().getPos());
                ClientHullMeshes.unload(e.getChunk().getPos());
            }
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            var level = Minecraft.getInstance().level;
            if (level != null) {
                DistantFields.expire(level.getGameTime());
                ClientCoreCache.sweep(level);
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientShots::onEntityTick);
        NeoForge.EVENT_BUS.addListener(ClientShots::onEntityLeave);
        com.en001.bulwark.client.map.XaeroMaps.register(NeoForge.EVENT_BUS);
        com.en001.bulwark.client.block.BlockVisualsClient.init(modBus);
        MatrixPacks.init(modBus);
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) ->
                net.createmod.ponder.foundation.PonderIndex.addPlugin(new com.en001.bulwark.client.ponder.BulwarkPonderPlugin()));
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(ItemTooltips::register));
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(PersonalClient::register));
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.client.visual.CameraShake::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.client.sound.FieldHum::onClientTick);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.client.sound.MachineHum::onClientTick);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.client.screen.ClientScreens::onClientTick);
        ClientWeather.install();
        NeoForge.EVENT_BUS.addListener(ClientWeather::onPlaySound);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener(com.en001.bulwark.client.visual.VisualRegistry.INSTANCE));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener(com.en001.bulwark.client.sound.SoundSets.INSTANCE));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item e) ->
                e.register((stack, layer) -> {
                    if (layer != 1) {
                        return -1;
                    }
                    String id = com.en001.bulwark.content.module.StyleCardItem.style(stack);
                    var def = id == null ? null : com.en001.bulwark.client.visual.VisualRegistry.INSTANCE
                            .styleDef(net.minecraft.resources.ResourceLocation.tryParse(id));
                    return 0xFF000000 | (def == null ? 0x8A8A8A : def.cardColor());
                }, com.en001.bulwark.registry.BulwarkRegistry.STYLE_CARD.get()));
    }
}
