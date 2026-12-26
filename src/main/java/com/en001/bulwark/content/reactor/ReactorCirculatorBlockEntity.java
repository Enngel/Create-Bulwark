package com.en001.bulwark.content.reactor;

import com.en001.bulwark.Bulwark;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.List;

public class ReactorCirculatorBlockEntity extends KineticBlockEntity {
    public static final TagKey<Fluid> COOLANT = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "reactor_coolant"));
    static final int CAPACITY = 8000;

    private SmartFluidTankBehaviour tank;
    private double owed;
    private int fillSignal = -1;

    public ReactorCirculatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        tank = SmartFluidTankBehaviour.single(this, CAPACITY);
        tank.getPrimaryHandler().setValidator(f -> f.getFluid().is(COOLANT));
        tank.forbidExtraction();
        behaviours.add(tank);
    }

    public IFluidHandler fluids() {
        return tank.getCapability();
    }

    public double fill() {
        return (double) tank.getPrimaryHandler().getFluidAmount() / CAPACITY;
    }

    public double flow() {
        return isOverStressed() ? 0 : Math.abs(getSpeed()) * ReactorRules.MB_PER_RPM;
    }

    double available() {
        return isRemoved() ? 0 : Math.max(0, Math.min(flow(), tank.getPrimaryHandler().getFluidAmount() - owed));
    }

    void draw(double amount) {
        owed += amount;
        int whole = (int) Math.floor(owed);
        if (whole > 0) {
            owed -= tank.getPrimaryHandler().drain(whole, IFluidHandler.FluidAction.EXECUTE).getAmount();
            setChanged();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && !level.isClientSide && level.getGameTime() % 10 == 0) {
            int s = ReactorRules.comparator(fill());
            if (s != fillSignal) {
                fillSignal = s;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("Owed", owed);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        owed = ReactorRules.clamp(tag.getDouble("Owed"), 0, 1);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.create_bulwark.reactor_circulator")));
        tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.reactor.circulator.flow",
                ReactorText.trim(flow()))).withStyle(flow() > 0 ? ChatFormatting.AQUA : ChatFormatting.GOLD));
        int amount = tank.getPrimaryHandler().getFluidAmount();
        tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.reactor.circulator.tank", amount, CAPACITY))
                .withStyle(amount > 0 ? ChatFormatting.GRAY : ChatFormatting.RED));
        ReactorCouplingBlockEntity.unmounted(tooltip, level, worldPosition, getBlockState());
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }
}
