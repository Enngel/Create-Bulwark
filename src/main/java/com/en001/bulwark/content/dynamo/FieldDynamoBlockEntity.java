package com.en001.bulwark.content.dynamo;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.client.GoggleText;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.ModuleLink;
import com.en001.bulwark.content.module.ModuleLinks;
import com.en001.bulwark.content.module.ModuleType;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class FieldDynamoBlockEntity extends KineticBlockEntity implements BulwarkModule {
    private final ModuleLink link = new ModuleLink();
    private int damage;

    public FieldDynamoBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public double fcPerTick() {
        float speed = Math.abs(getSpeed());
        if (speed < BulwarkConfig.get(BulwarkConfig.DYNAMO_MIN_RPM) || isOverStressed() || isolated()) {
            return 0.0;
        }
        return speed * BulwarkConfig.get(BulwarkConfig.DYNAMO_FC_PER_RPM) * bulwark$health();
    }

    @Override
    public int bulwark$damage() {
        return damage;
    }

    @Override
    public void bulwark$setDamage(int level) {
        int v = Math.max(0, Math.min(com.en001.bulwark.content.module.ModuleDamage.MAX, level));
        if (v != damage) {
            damage = v;
            setChanged();
            sendData();
        }
    }

    public boolean isolated() {
        return level != null && level.hasNeighborSignal(worldPosition);
    }

    public boolean overstressed() {
        return isOverStressed();
    }

    public boolean underspeed() {
        float speed = Math.abs(getSpeed());
        return speed > 0 && speed < BulwarkConfig.get(BulwarkConfig.DYNAMO_MIN_RPM) && !isOverStressed() && !isolated();
    }

    @Override
    public ModuleType bulwark$type() {
        return ModuleType.FIELD_DYNAMO;
    }

    @Override
    public ModuleLink bulwark$link() {
        return link;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ModuleLinks.loaded(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        link.write(tag, "BulwarkCore");
        tag.putInt("BulwarkDamage", damage);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        link.read(tag, "BulwarkCore");
        damage = Math.max(0, Math.min(com.en001.bulwark.content.module.ModuleDamage.MAX, tag.getInt("BulwarkDamage")));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean added = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        GoggleText.dynamo(Math.abs(getSpeed()), isOverStressed(), isolated(), bulwark$field(), tooltip);
        GoggleText.moduleDamage(damage, tooltip);
        return true;
    }
}
