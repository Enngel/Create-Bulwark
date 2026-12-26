package com.en001.bulwark.content.reactor;

import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.content.module.SmartModuleBlockEntity;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.FieldEnergy;
import com.en001.bulwark.core.GeneratorClass;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ReactorCouplingBlockEntity extends SmartModuleBlockEntity {
    public enum Priority implements INamedIconOptions {
        VITAL(AllIcons.I_PRIORITY_VERY_HIGH), NORMAL(AllIcons.I_PRIORITY_HIGH), SPARE(AllIcons.I_PRIORITY_LOW);

        private final AllIcons icon;

        Priority(AllIcons icon) {
            this.icon = icon;
        }

        @Override
        public AllIcons getIcon() {
            return icon;
        }

        @Override
        public String getTranslationKey() {
            return "create_bulwark.reactor.priority." + name().toLowerCase(Locale.ROOT);
        }
    }

    private ReactorBoxes.Option<Priority> priority;
    private long secondSum;
    private long lastSecond;
    private int loadSignal;

    private float glow, glowBefore;

    public ReactorCouplingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(ModuleType.REACTOR_COUPLING, type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        priority = new ReactorBoxes.Option<>(Priority.class, Component.translatable("create_bulwark.reactor.priority"), this,
                new ReactorBoxes.Front(8, 2.75, 16.05), this::mayBeUsedBy);
        priority.setValue(Priority.NORMAL.ordinal());
        behaviours.add(priority);
    }

    public Priority priority() {
        return priority.get();
    }

    private CoreAssembly field() {
        if (isRemoved() || !(level instanceof ServerLevel sl)) {
            return null;
        }
        CoreAssembly field = FieldEnergy.field(sl, core());
        return field != null && field.ownsPortClaim(bulwark$link().claimedAt()) && field.generatorClass() != GeneratorClass.ANCHOR ? field : null;
    }

    long request(long now, Set<BlockPos> served) {
        CoreAssembly field = field();
        return field == null || !served.add(core()) ? 0 : field.acceptFe(Integer.MAX_VALUE, true, false, now);
    }

    long send(long amount, long now) {
        CoreAssembly field = field();
        int got = field == null ? 0 : field.acceptFe((int) Math.min(Integer.MAX_VALUE, amount), false, false, now);
        secondSum += got;
        return got;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            glowBefore = glow;
            glow += (glowTarget() - glow) * 0.15f;
            return;
        }
        if (level.getGameTime() % 20 == 0) {
            long sec = secondSum;
            secondSum = 0;
            if (sec != lastSecond) {
                lastSecond = sec;
                sendData();
            }
            ReactorConsoleBlockEntity r = reactor();
            long full = r == null ? 0 : r.core().fullOutput();
            int s = full > 0 ? ReactorRules.comparator(lastSecond / 20.0 / full) : 0;
            if (s != loadSignal) {
                loadSignal = s;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    int loadSignal() {
        return loadSignal;
    }

    private ReactorConsoleBlockEntity reactor() {
        return ReactorLookup.behind(level, worldPosition, getBlockState().getValue(ReactorMountBlock.FACING));
    }

    private float glowTarget() {
        ReactorConsoleBlockEntity r = lastSecond > 0 ? reactor() : null;
        return r == null || r.view().full() <= 0 ? 0f : (float) (0.35 + 0.65 * Math.min(1.0, lastSecond / 20.0 / r.view().full()));
    }

    public float glow(float partial) {
        return glowBefore + (glow - glowBefore) * partial;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putLong("LastSecond", lastSecond);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            lastSecond = tag.getLong("LastSecond");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.create_bulwark.reactor_field_coupling")));
        BlockPos served = bulwark$field();
        var status = served == null ? null : com.en001.bulwark.client.ClientCoreCache.get(served);
        if (status == null || !status.bulwark()) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.energy_port.goggles_unlinked"))
                    .withStyle(ChatFormatting.RED));
        } else {
            tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.reactor.coupling.sends",
                    ReactorText.fe(lastSecond / 20))).withStyle(ChatFormatting.AQUA));
            if (status.feCapacity() > 0) {
                tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.energy.goggles_store",
                        ReactorText.fe((long) status.feStored()), ReactorText.fe((long) status.feCapacity()))).withStyle(ChatFormatting.GRAY));
            }
        }
        unmounted(tooltip, level, worldPosition, getBlockState());
        return true;
    }

    static void unmounted(List<Component> tooltip, Level level, BlockPos pos, BlockState state) {
        Direction out = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : null;
        if (out != null && ReactorLookup.behind(level, pos, out) == null) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.reactor.unmounted")).withStyle(ChatFormatting.RED));
        }
    }
}
