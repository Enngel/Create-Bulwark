package com.en001.bulwark.registry;

import com.en001.bulwark.content.service.PaidTimeSource;
import com.en001.bulwark.content.service.ServiceMeterBlock;
import com.en001.bulwark.content.service.ServiceMeterBlockEntity;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.entry.RegistryEntry;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

import static com.en001.bulwark.registry.BulwarkRegistry.REGISTRATE;

public final class ServiceRegistry {
    public static final BlockEntry<ServiceMeterBlock> SERVICE_METER = REGISTRATE
            .block("service_meter", ServiceMeterBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.TERRACOTTA_YELLOW).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntityEntry<ServiceMeterBlockEntity> SERVICE_METER_BE = REGISTRATE
            .blockEntity("service_meter", ServiceMeterBlockEntity::new)
            .validBlocks(SERVICE_METER)
            .register();

    public static final RegistryEntry<DisplaySource, PaidTimeSource> DS_PAID_TIME =
            REGISTRATE.displaySource("paid_time", PaidTimeSource::new).register();

    private ServiceRegistry() {
    }

    public static void init() {
    }
}
