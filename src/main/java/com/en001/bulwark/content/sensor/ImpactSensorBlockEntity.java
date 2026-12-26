package com.en001.bulwark.content.sensor;

import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.content.module.SmartModuleBlockEntity;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.SectorModel;
import com.en001.bulwark.core.io.FieldSignals;
import com.en001.bulwark.damage.ProfileManager;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class ImpactSensorBlockEntity extends SmartModuleBlockEntity {
    public record Heard(long tick, String type, double damage, int strength, Direction side, int sector) {
    }

    private SensorFilter filter;
    private Direction watched;
    private Heard last;
    private int hits;
    private final ImpactPulse pulse = new ImpactPulse();
    private final ImpactRate rate = new ImpactRate();
    private int shownRate;
    private boolean unsynced;

    public ImpactSensorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(ModuleType.IMPACT_SENSOR, type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        filter = new SensorFilter(this);
        behaviours.add(filter);
    }

    public static void hear(ServerLevel level, BlockPos core, FieldSignals.Signal signal) {
        if (signal.kind() == FieldSignals.Kind.PROTOCOL) {
            return;
        }
        CoreAssembly a = CoreAssembly.of(level, core);
        if (a == null || a.sensors().isEmpty()) {
            return;
        }
        boolean hit = signal.kind() == FieldSignals.Kind.HIT;
        boolean placed = hit || signal.kind() == FieldSignals.Kind.BREAK;
        int strength = hit ? ImpactPulse.strength(signal.amount(), a.maxIntegrity()) : 15;
        Direction side = placed ? a.hitSide(signal.at()) : null;
        int sector = placed && signal.at() != null ? a.sectorAt(signal.at()) : -1;
        ImpactClass type = placed ? ImpactClass.parse(ProfileManager.type(signal.cause()).category()) : ImpactClass.FALL;
        Heard heard = new Heard(level.getGameTime(), signal.cause(), signal.amount(), strength, side, sector);
        for (BlockPos p : a.sensors().toArray(BlockPos[]::new)) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof ImpactSensorBlockEntity s && s.wants(signal.kind(), type, heard)) {
                s.record(level, heard, !hit);
            }
        }
    }

    private boolean wants(FieldSignals.Kind kind, ImpactClass type, Heard heard) {
        return filter.listens().hears(kind, type) && heard.strength() >= filter.minimum()
                && (watched == null || heard.side() == null || heard.side() == watched);
    }

    private void record(ServerLevel level, Heard heard, boolean breaksOrFalls) {
        if (rate.counts(breaksOrFalls, heard.tick())) {
            last = heard;
            hits++;
            rate.add(heard.tick());
        }
        unsynced = true;
        level.blockEntityChanged(worldPosition);
        ImpactSensorBlock.Mode mode = mode();
        int face = mode == ImpactSensorBlock.Mode.DIRECTIONAL && heard.side() != null ? heard.side().ordinal() : -1;
        int[] before = pulse.save();
        if (pulse.hit(face, heard.strength(), mode.holdTicks(), heard.tick())) {
            show(level, before);
        }
        plan(level, heard.tick());
    }

    void window(ServerLevel level) {
        int[] before = pulse.save();
        if (pulse.window(mode() == ImpactSensorBlock.Mode.ALARM, level.getGameTime())
                || pulse.max() != getBlockState().getValue(ImpactSensorBlock.POWER)) {
            show(level, before);
        }
        plan(level, level.getGameTime());
    }

    private void plan(ServerLevel level, long now) {
        int next = pulse.next(mode().holdTicks(), now);
        if (next > 0 && !level.getBlockTicks().hasScheduledTick(worldPosition, getBlockState().getBlock())) {
            level.scheduleTick(worldPosition, getBlockState().getBlock(), next);
        }
    }

    private void show(ServerLevel level, int[] before) {
        if (getBlockState().getBlock() instanceof ImpactSensorBlock b) {
            b.output(level, worldPosition, getBlockState(), before, pulse.save());
        }
    }

    void silence(ServerLevel level) {
        int[] before = pulse.save();
        pulse.clear();
        show(level, before);
    }

    private ImpactSensorBlock.Mode mode() {
        return getBlockState().getValue(ImpactSensorBlock.MODE);
    }

    int face(Direction face) {
        return pulse.face(face.ordinal());
    }

    Direction watch(Direction side) {
        watched = side == watched ? null : side;
        setChanged();
        sendData();
        return watched;
    }

    boolean mayBeSetBy(net.minecraft.world.entity.player.Player player) {
        return mayBeUsedBy(player);
    }

    public Heard last() {
        return last;
    }

    public int hits() {
        return hits;
    }

    public int hitsPerMinute() {
        return level == null ? 0 : rate.perMinute(level.getGameTime());
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level == null || level.isClientSide) {
            return;
        }
        int now = shownRate == 0 && !unsynced ? 0 : hitsPerMinute();
        if (unsynced || now != shownRate) {
            shownRate = now;
            unsynced = false;
            sendData();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Hits", hits);
        if (watched != null) {
            tag.putString("Watched", watched.getSerializedName());
        }
        if (last != null) {
            tag.putLong("LastHit", last.tick());
            tag.putString("Type", last.type());
            tag.putDouble("Damage", last.damage());
            tag.putInt("Strength", last.strength());
            tag.putInt("Sector", last.sector());
            if (last.side() != null) {
                tag.putString("Side", last.side().getSerializedName());
            }
        }
        if (clientPacket) {
            tag.putInt("Rate", shownRate);
        } else {
            tag.putIntArray("Faces", pulse.save());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        hits = tag.getInt("Hits");
        watched = tag.contains("Watched") ? Direction.byName(tag.getString("Watched")) : null;
        last = tag.contains("LastHit") && tag.getLong("LastHit") > 0 ? new Heard(tag.getLong("LastHit"), tag.getString("Type"),
                tag.getDouble("Damage"), tag.getInt("Strength"), tag.contains("Side") ? Direction.byName(tag.getString("Side")) : null,
                tag.contains("Sector") ? tag.getInt("Sector") : -1) : null;
        if (clientPacket) {
            shownRate = tag.getInt("Rate");
        } else {
            pulse.load(tag.getIntArray("Faces"), 0);
        }
    }

    @Override
    public List<Component> brief() {
        return last == null || level == null ? List.of() : List.of(describe(last, level.getGameTime()));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(line(Component.translatable("create_bulwark.sensor.mode",
                Component.translatable("create_bulwark.sensor.mode." + mode().getSerializedName())).withStyle(ChatFormatting.AQUA)));
        tooltip.add(line(Component.translatable("create_bulwark.sensor.hears", Component.translatable(filter.listens().key()), filter.minimum())
                .withStyle(ChatFormatting.AQUA)));
        if (watched != null) {
            tooltip.add(line(Component.translatable("create_bulwark.sensor.watches", side(watched)).withStyle(ChatFormatting.AQUA)));
        }
        tooltip.add(line(Component.translatable("create_bulwark.sensor.output", getBlockState().getValue(ImpactSensorBlock.POWER))
                .withStyle(ChatFormatting.WHITE)));
        tooltip.add(line(Component.translatable("create_bulwark.sensor.hits", hits).append(Component.literal("  "))
                .append(Component.translatable("create_bulwark.sensor.rate", shownRate)).withStyle(ChatFormatting.GRAY)));
        if (last != null && level != null) {
            tooltip.add(line(describe(last, level.getGameTime()).withStyle(ChatFormatting.GRAY)));
        }
        return true;
    }

    public static MutableComponent describe(Heard h, long now) {
        MutableComponent c = Component.translatable("create_bulwark.sensor.last", typeName(h.type()));
        if (h.damage() > 0) {
            c.append(", ").append(Component.translatable("create_bulwark.sensor.damage", Math.round(h.damage())));
        }
        if (h.side() != null) {
            c.append(", ").append(Component.translatable("create_bulwark.sensor.side", side(h.side())));
            if (h.sector() >= 0 && h.sector() < SectorModel.COUNT) {
                c.append(" (").append(Component.translatable("create_bulwark.sector." + SectorModel.IDS[h.sector()])).append(")");
            }
        }
        return c.append(", ").append(Component.translatable("create_bulwark.sensor.ago", Math.max(0, now - h.tick()) / 20));
    }

    private static Component typeName(String type) {
        int colon = type.indexOf(':');
        String path = type.substring(colon + 1);
        return Component.translatableWithFallback((colon < 0 ? "create_bulwark" : type.substring(0, colon)) + ".damage_type." + path,
                path.replace('_', ' '));
    }

    private static Component side(Direction d) {
        return Component.translatable("create_bulwark.direction." + d.getSerializedName());
    }
}
