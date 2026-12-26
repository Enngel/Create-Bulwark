package com.en001.bulwark.content.module;

import com.en001.bulwark.client.GoggleText;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class BulwarkModuleBlockEntity extends BlockEntity implements BulwarkModule, IHaveGoggleInformation {
    private final ModuleLink link = new ModuleLink();
    private int comparator;
    private int damage;

    public float visualAngle;
    public float visualAngle2;
    public float visualSpeed;
    public float visualTime = -1;

    public BulwarkModuleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public ModuleType bulwark$type() {
        return getBlockState().getBlock() instanceof BulwarkModuleBlock b ? b.type() : ModuleType.INTEGRITY_MATRIX;
    }

    @Override
    public ModuleLink bulwark$link() {
        return link;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ModuleLinks.loaded(this);
        if (damage > 0 && level instanceof net.minecraft.server.level.ServerLevel sl) {
            ModuleDamage.showCracks(sl, worldPosition, damage);
        }
    }

    @Override
    public int bulwark$damage() {
        return ModuleDamage.damageable(bulwark$type()) ? damage : 0;
    }

    @Override
    public void bulwark$setDamage(int level) {
        int v = Math.max(0, Math.min(ModuleDamage.MAX, level));
        if (v != damage && ModuleDamage.damageable(bulwark$type())) {
            damage = v;
            setChanged();
            if (this.level != null && !this.level.isClientSide) {
                this.level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }

    public int comparator() {
        return comparator;
    }

    public void setComparator(int value) {
        comparator = value;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        link.write(tag, "Core");
        tag.putInt("Comparator", comparator);
        if (damage > 0) {
            tag.putInt("Damage", damage);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        link.read(tag, "Core");
        comparator = tag.getInt("Comparator");
        damage = Math.max(0, Math.min(ModuleDamage.MAX, tag.getInt("Damage")));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        link.write(tag, "Core");
        tag.putInt("Damage", damage);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean added = GoggleText.module(bulwark$type(), bulwark$field(), tooltip, isPlayerSneaking);
        GoggleText.moduleDamage(bulwark$damage(), tooltip);
        return added || bulwark$damage() > 0;
    }
}
