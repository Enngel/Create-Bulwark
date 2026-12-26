package com.en001.bulwark.content.architect;

import com.en001.bulwark.content.module.PatternProjectorBlockEntity;
import com.en001.bulwark.content.shape.ShapeSource;
import com.en001.bulwark.core.BulwarkCoreHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class ArchitectTableBlockEntity extends PatternProjectorBlockEntity {
    private String legacyShapeType = "";
    private double legacySize = 1.0;

    public ArchitectTableBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public String legacyShapeType() {
        return legacyShapeType;
    }

    public double legacySize() {
        return legacySize;
    }

    public void clearLegacyShape() {
        if (legacyShapeType.isEmpty() && legacySize == 1.0) {
            return;
        }
        legacyShapeType = "";
        legacySize = 1.0;
        setChanged();
    }

    @Override
    public void apply(String style, int color, float opacity, float speed, float scale) {
        if (level != null && !level.isClientSide) {
            BlockPos core = bulwark$core();
            if (core != null && level.getBlockEntity(core) instanceof BulwarkCoreHolder h) {
                h.bulwark$assembly().writeStyleId(style == null || style.length() > 120 ? "" : style);
                h.bulwark$assembly().writeLook(color, opacity, speed, scale);
            }
        }
    }

    @Override
    public void mirror(String style, int color, float opacity, float speed, float scale) {
    }

    @Override
    protected void writeToCore() {
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!legacyShapeType.isEmpty()) {
            tag.putString("ShieldType", legacyShapeType);
        }
        if (legacySize != 1.0) {
            tag.putDouble("Size", legacySize);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        legacyShapeType = tag.getString("ShieldType");
        legacySize = tag.contains("Size") ? ShapeSource.clampSize(tag.getDouble("Size")) : 1.0;
    }
}
