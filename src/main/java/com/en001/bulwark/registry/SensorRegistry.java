package com.en001.bulwark.registry;

import com.en001.bulwark.content.sensor.ImpactSensorBlock;
import com.en001.bulwark.content.sensor.ImpactSensorBlockEntity;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

import static com.en001.bulwark.registry.BulwarkRegistry.REGISTRATE;

public final class SensorRegistry {
    public static final BlockEntry<ImpactSensorBlock> IMPACT_SENSOR = REGISTRATE.block("field_impact_sensor", ImpactSensorBlock::new)
            .initialProperties(() -> Blocks.COPPER_BLOCK)
            .properties(p -> p.mapColor(MapColor.TERRACOTTA_YELLOW).strength(2.0f, 6.0f).sound(SoundType.COPPER).noOcclusion()
                    .lightLevel(s -> s.getValue(ImpactSensorBlock.POWER) > 0 ? 9 : 0))
            .item().build()
            .register();

    public static final BlockEntityEntry<ImpactSensorBlockEntity> IMPACT_SENSOR_BE = REGISTRATE
            .blockEntity("field_impact_sensor", ImpactSensorBlockEntity::new)
            .validBlocks(IMPACT_SENSOR)
            .register();

    private SensorRegistry() {
    }

    public static void init() {
    }
}
