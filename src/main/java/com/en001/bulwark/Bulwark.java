package com.en001.bulwark;

import com.en001.bulwark.command.BulwarkCommands;
import com.en001.bulwark.compat.SelfCheck;
import com.en001.bulwark.damage.ProfileManager;
import com.en001.bulwark.network.BulwarkNetwork;
import com.en001.bulwark.registry.BulwarkRegistry;
import com.mojang.logging.LogUtils;
import com.simibubi.create.api.stress.BlockStressValues;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(Bulwark.MOD_ID)
public final class Bulwark {
    public static final String MOD_ID = "create_bulwark";
    public static final Logger LOG = LogUtils.getLogger();

    public Bulwark(IEventBus modBus, ModContainer container) {
        com.en001.bulwark.registry.BulwarkRegistrate.INSTANCE.registerEventListeners(modBus);
        BulwarkRegistry.init();
        BulwarkRegistry.TABS.register(modBus);
        BulwarkRegistry.COMPONENTS.register(modBus);
        com.en001.bulwark.registry.BulwarkSounds.register(modBus);
        com.en001.bulwark.registry.PassageRegistry.register(modBus);
        com.en001.bulwark.registry.EnergyRegistry.register(modBus);
        com.en001.bulwark.registry.GeneratorRegistry.register(modBus);
        com.en001.bulwark.registry.AnchorRegistry.register(modBus);
        com.en001.bulwark.registry.ReactorRegistry.register(modBus);
        com.en001.bulwark.registry.PersonalRegistry.register();
        modBus.addListener(BulwarkRegistry::fillTab);
        container.registerConfig(ModConfig.Type.CLIENT, com.en001.bulwark.client.BulwarkClientConfig.SPEC);
        container.registerConfig(ModConfig.Type.SERVER, BulwarkConfig.SPEC);

        modBus.addListener(BulwarkNetwork::register);
        modBus.addListener(this::commonSetup);

        NeoForge.EVENT_BUS.addListener(BulwarkCommands::register);
        NeoForge.EVENT_BUS.addListener(ProfileManager::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.core.CrystalLoader::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.core.StaticState::onServerStopped);
        NeoForge.EVENT_BUS.addListener(ProfileManager::onTagsUpdated);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.shape.ShieldTypes::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.shape.ShieldTypes::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.core.ProjectileOrigins::onJoin);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.field.PassageHooks::onPlace);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.core.StatusDelivery::onChunkSent);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.field.ShotSweep::onPre);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.field.ShotSweep::onPost);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.field.PerkAuras::onFall);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.field.PerkAuras::onVisibility);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.field.BlastFilter::onDetonate);
        com.en001.bulwark.visibility.FieldPresence.register(NeoForge.EVENT_BUS);

        if (FMLEnvironment.dist.isClient()) {
            com.en001.bulwark.client.BulwarkClient.init(modBus);
        }
        SelfCheck.logVerdict();
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            BlockStressValues.IMPACTS.register(BulwarkRegistry.FIELD_DYNAMO.get(),
                    () -> BulwarkConfig.get(BulwarkConfig.DYNAMO_STRESS_PER_RPM));
            BulwarkRegistry.bindDisplaySources(BulwarkRegistry.SIGNAL_INTERFACE.get(), BulwarkRegistry.THREAT_RELAY.get(),
                    com.en001.bulwark.registry.IoRegistry.FIELD_LINK.get(), com.en001.bulwark.registry.SensorRegistry.IMPACT_SENSOR.get());
            com.simibubi.create.api.behaviour.display.DisplaySource.BY_BLOCK.add(com.en001.bulwark.registry.ServiceRegistry.SERVICE_METER.get(),
                    com.en001.bulwark.registry.ServiceRegistry.DS_PAID_TIME.get());
            BulwarkRegistry.bindDisplaySources(com.en001.bulwark.registry.GeneratorRegistry.blocksAndParts());
            com.en001.bulwark.core.io.SectorBridge.provider(a -> {
                if (!a.sectorMode() && a.gateMask() == 0) {
                    return null;
                }
                java.util.List<java.util.Map<String, Object>> out = new java.util.ArrayList<>();
                com.en001.bulwark.core.SectorModel s = a.sectors();
                for (int i = 0; i < com.en001.bulwark.core.SectorModel.COUNT; i++) {
                    boolean gate = (a.gateMask() & (1 << i)) != 0;
                    java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("side", com.en001.bulwark.core.SectorModel.IDS[i]);
                    m.put("fill", a.sectorMode() ? s.fill(i) : 1.0);
                    m.put("open", gate || (a.sectorMode() && s.down(i)));
                    m.put("gate", gate);
                    m.put("threat", a.focusSector() == i);
                    out.add(m);
                }
                return out;
            });
            if (net.neoforged.fml.ModList.get().isLoaded("ntgl")) {
                com.en001.bulwark.compat.ntgl.NtglCompat.registerBeamHook();
            }
        });
    }
}
