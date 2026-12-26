package com.en001.bulwark.content.module;

import com.en001.bulwark.content.link.ChannelBox;
import com.en001.bulwark.content.link.ChannelText;
import com.en001.bulwark.content.link.InputPort;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.io.IoChannel;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class SignalInterfaceBlockEntity extends SmartModuleBlockEntity {
    private static final BehaviourType<ChannelBox> INPUT = new BehaviourType<>("signal_input");
    private static final BehaviourType<ChannelBox> OUTPUT = new BehaviourType<>("signal_output");
    private static final int SYNC_GAP_TICKS = 5;

    private ChannelBox input;
    private ChannelBox output;
    private final SignalInput signal = new SignalInput();
    private final InputPort port;
    private int strength;
    private int comparator;
    private long lastSync = Long.MIN_VALUE / 2;
    private int synced;

    public SignalInterfaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(ModuleType.SIGNAL_INTERFACE, type, pos, state);
        port = new InputPort(pos);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        input = ChannelBox.input(this, new ModuleValueBox(3, 3, 0.4f), INPUT).onClick(this::click);
        output = ChannelBox.output(this, new ModuleValueBox(13, 3, 0.4f), OUTPUT).onClick(this::click);
        behaviours.add(input);
        behaviours.add(output);
    }

    public IoChannel input() {
        return input.get().channel();
    }

    public IoChannel output() {
        return output.get().channel();
    }

    public int commands() {
        return signal.pulseMode() ? signal.latched() ? 15 : 0 : strength;
    }

    public int comparator() {
        return comparator;
    }

    public boolean pulseMode() {
        return signal.pulseMode();
    }

    public boolean pulseControl() {
        return signal.pulseMode() && input() == IoChannel.STANDBY && level instanceof ServerLevel sl && mayCommand(sl, sl.getGameTime());
    }

    void updateSignal(int value, boolean trigger) {
        boolean toggled = signal.observe(value > 0, trigger);
        if (value != strength || toggled) {
            strength = value;
            if (level instanceof ServerLevel sl) {
                sl.blockEntityChanged(worldPosition);
                serve(sl);
            }
        }
    }

    private void click(Player player) {
        if (player instanceof ServerPlayer p && getBlockState().getBlock() instanceof SignalInterfaceBlock b) {
            b.click(p, worldPosition);
        }
    }

    void changeMode(boolean wasEnabled) {
        IoChannel ch = input();
        signal.changeMode(strength > 0, ch == IoChannel.STANDBY ? wasEnabled : ch != IoChannel.ENABLE || !wasEnabled);
        changed();
    }

    void toggle() {
        signal.toggle();
        changed();
    }

    private void changed() {
        setChanged();
        sendData();
        if (level instanceof ServerLevel sl) {
            serve(sl);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl) {
            if (sl.isAreaLoaded(worldPosition, 2)) {
                updateSignal(sl.getBestNeighborSignal(worldPosition), false);
            }
            if (core() != null && mayCommand(sl, sl.getGameTime())) {
                port.publish(sl, core(), input(), commands(), true);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level instanceof ServerLevel sl) {
            serve(sl);
        }
    }

    private void serve(ServerLevel sl) {
        long now = sl.getGameTime();
        int reads = 0;
        if (bulwark$connected(now) && mayCommand(sl, now)) {
            port.publish(sl, core(), input(), commands(), false);
            CoreAssembly a = CoreAssembly.of(sl, core());
            reads = a == null ? 0 : a.ports().get(sl, core(), output());
        } else {
            port.withdraw(sl);
        }
        if (reads != comparator) {
            comparator = reads;
            setChanged();
        }
        int shows = strength * 16 + comparator;
        if (shows != synced && now - lastSync >= SYNC_GAP_TICKS) {
            synced = shows;
            lastSync = now;
            sendData();
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level instanceof ServerLevel sl) {
            port.forget(sl);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Strength", strength);
        tag.putBoolean("Powered", signal.powered());
        if (signal.pulseMode()) {
            tag.putBoolean("PulseMode", true);
            tag.putBoolean("LatchedStandby", signal.latched());
        }
        tag.putInt("Comparator", comparator);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        signal.load(tag.getBoolean("Powered"), tag.getBoolean("PulseMode"), tag.getBoolean("LatchedStandby"));
        strength = tag.contains("Strength") ? tag.getInt("Strength") : signal.powered() ? 15 : 0;
        comparator = tag.getInt("Comparator");
    }

    @Override
    public List<Component> brief() {
        return List.of(ChannelText.brief(input(), commands()), ChannelText.brief(output(), comparator));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(line(Component.translatable(!signal.pulseMode() ? "create_bulwark.signal.level"
                : signal.latched() ? "create_bulwark.signal.pulse_on" : "create_bulwark.signal.pulse_off").withStyle(ChatFormatting.GOLD)));
        ChannelText.add(tooltip, input(), commands());
        ChannelText.add(tooltip, output(), comparator);
        return true;
    }
}
