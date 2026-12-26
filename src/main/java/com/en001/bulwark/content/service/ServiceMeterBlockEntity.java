package com.en001.bulwark.content.service;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.content.module.SmartModuleBlockEntity;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.registry.BulwarkSounds;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;

public class ServiceMeterBlockEntity extends SmartModuleBlockEntity {
    private static final int SYNC_TICKS = 100;
    private static final double HEARD = 32;

    private PriceBox price;
    private long left;
    private long full;
    private boolean powered;
    private boolean runs;
    private boolean locks;
    private int comparator;
    private long payments;
    private long soldTicks;
    private double feUsed;
    public float hand, flag;

    public ServiceMeterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(ModuleType.SERVICE_METER, type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        price = new PriceBox(this, new CenteredSideValueBoxTransform((state, side) ->
                side.getAxis() == state.getValue(ServiceMeterBlock.FACING).getClockWise().getAxis()));
        behaviours.add(price);
    }

    public long left() {
        return left;
    }

    public long full() {
        return full;
    }

    public boolean runs() {
        return runs;
    }

    boolean locks() {
        return locks;
    }

    int comparator() {
        return comparator;
    }

    void input(ServerLevel sl, boolean high, boolean trigger) {
        boolean rise = trigger && high && !powered;
        if (high != powered) {
            powered = high;
            setChanged();
        }
        if (rise) {
            pay(sl, true);
        }
    }

    boolean pay(ServerLevel sl, boolean sale) {
        long bought = MeterRules.bought(price.getValue());
        if (!MeterRules.fits(left, bought, most())) {
            sound(sl, BulwarkSounds.MACHINE_LATCH.get(), 0.6f);
            return false;
        }
        left += bought;
        full = left;
        if (sale) {
            payments++;
            soldTicks += bought;
        }
        com.en001.bulwark.core.FieldMetrics.inc(sale ? "meter:payment" : "meter:gift");
        sound(sl, BulwarkSounds.EMERGENCY_CELL_IN.get(), 1.2f);
        serve(sl);
        setChanged();
        sendData();
        return true;
    }

    private static long most() {
        return (long) BulwarkConfig.get(ServiceConfig.MOST_HOURS) * MeterRules.HOUR;
    }

    @Override
    public void tick() {
        super.tick();
        if (level instanceof ServerLevel sl) {
            serve(sl);
            if (runs) {
                spend(sl);
            }
        } else if (runs && left > 0) {
            left--;
        }
    }

    private CoreAssembly field(ServerLevel sl) {
        return core() != null && sl.isLoaded(core()) ? CoreAssembly.of(sl, core()) : null;
    }

    private void spend(ServerLevel sl) {
        CoreAssembly a = field(sl);
        left--;
        if (a != null && bulwark$connected(sl.getGameTime())) {
            feUsed += a.drawPerTick();
        }
        sl.blockEntityChanged(worldPosition);
        if (left == MeterRules.WARNING && full > 2L * MeterRules.WARNING) {
            sound(sl, BulwarkSounds.FIELD_LOW_ENERGY.get(), 1.0f);
            tell(sl, Component.translatable("create_bulwark.meter.tell.ending").withStyle(ChatFormatting.GOLD));
        } else if (left <= 0) {
            left = 0;
            sound(sl, BulwarkSounds.MACHINE_LATCH.get(), 0.7f);
            tell(sl, Component.translatable("create_bulwark.meter.tell.over").withStyle(ChatFormatting.RED));
            serve(sl);
        }
    }

    private void serve(ServerLevel sl) {
        long now = sl.getGameTime();
        CoreAssembly a = field(sl);
        boolean go = MeterRules.counts(left, bulwark$connected(now), a != null && a.state().projecting());
        if (go != runs || go && now % SYNC_TICKS == 0) {
            runs = go;
            sendData();
        }
        int c = MeterRules.comparator(left, full);
        if (c != comparator) {
            comparator = c;
            setChanged();
        }
        boolean lock = !MeterRules.fits(left, MeterRules.bought(price.getValue()), most());
        if (lock != locks) {
            locks = lock;
            sl.neighborChanged(worldPosition.above(), getBlockState().getBlock(), worldPosition);
        }
        BlockState state = getBlockState();
        if (state.getValue(ServiceMeterBlock.POWERED) != left > 0) {
            sl.setBlock(worldPosition, state.setValue(ServiceMeterBlock.POWERED, left > 0), Block.UPDATE_ALL);
        }
    }

    Component status() {
        MutableComponent c = left <= 0 ? Component.translatable("create_bulwark.meter.none")
                : Component.translatable("create_bulwark.meter.left", MeterRules.clock(left));
        return c.append(". ").append(Component.translatable("create_bulwark.meter.buys", PriceBox.text(price.getValue())));
    }

    private void sound(ServerLevel sl, SoundEvent s, float pitch) {
        sl.playSound(null, worldPosition, s, SoundSource.BLOCKS, 1.0f, pitch);
    }

    private void tell(ServerLevel sl, Component message) {
        Vec3 at = com.en001.bulwark.util.WorldPos.of(sl, Vec3.atCenterOf(worldPosition));
        for (ServerPlayer p : sl.players()) {
            if (com.en001.bulwark.util.WorldPos.of(sl, p.position()).distanceToSqr(at) <= HEARD * HEARD) {
                p.displayClientMessage(message, true);
            }
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putLong("Left", left);
        tag.putLong("Full", full);
        tag.putBoolean("Runs", runs);
        tag.putLong("Payments", payments);
        tag.putLong("SoldTicks", soldTicks);
        tag.putDouble("FeUsed", feUsed);
        if (!clientPacket) {
            tag.putBoolean("Powered", powered);
            tag.putBoolean("Locks", locks);
            tag.putInt("Comparator", comparator);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        left = Math.max(0, tag.getLong("Left"));
        full = Math.max(left, tag.getLong("Full"));
        runs = tag.getBoolean("Runs");
        payments = Math.max(0, tag.getLong("Payments"));
        soldTicks = Math.max(0, tag.getLong("SoldTicks"));
        double fe = tag.getDouble("FeUsed");
        feUsed = Double.isFinite(fe) && fe > 0 ? fe : 0;
        if (!clientPacket) {
            powered = tag.getBoolean("Powered");
            locks = tag.getBoolean("Locks");
            comparator = Math.max(0, Math.min(15, tag.getInt("Comparator")));
        }
    }

    @Override
    public List<Component> brief() {
        return List.of(left <= 0 ? Component.translatable("create_bulwark.meter.none").withStyle(ChatFormatting.GRAY)
                : Component.translatable("create_bulwark.meter.left", MeterRules.clock(left)).withStyle(ChatFormatting.AQUA));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        brief().forEach(c -> tooltip.add(line(c)));
        if (left > 0 && !runs) {
            tooltip.add(line(Component.translatable("create_bulwark.meter.waits").withStyle(ChatFormatting.GOLD)));
        }
        tooltip.add(line(Component.translatable("create_bulwark.meter.buys", PriceBox.text(price.getValue())).withStyle(ChatFormatting.GRAY)));
        tooltip.add(line(Component.translatable("create_bulwark.meter.sold", payments, MeterRules.clock(soldTicks)).withStyle(ChatFormatting.GRAY)));
        if (feUsed >= 1) {
            tooltip.add(line(Component.translatable("create_bulwark.meter.used", String.format(Locale.ROOT, "%,.0f", feUsed)).withStyle(ChatFormatting.GRAY)));
        }
        return true;
    }
}
