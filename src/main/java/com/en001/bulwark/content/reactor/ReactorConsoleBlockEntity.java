package com.en001.bulwark.content.reactor;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.module.BulwarkModuleBlock;
import com.en001.bulwark.content.module.BulwarkModuleBlockEntity;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.io.ComputerAccess;
import com.en001.bulwark.registry.BulwarkSounds;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ReactorConsoleBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final int SCAN_TICKS = 20, SYNC_TICKS = 10;

    private final ReactorCore core = new ReactorCore();
    private ScrollValueBehaviour limit;
    private ReactorBoxes.Option<ReactorControl> control;

    private boolean formed;
    private int stages = 1;
    private boolean handStop;
    private static final int HAND_TICKS = 10;
    private long handPulled = -HAND_TICKS;
    private ReactorStructure.Problem problem = ReactorStructure.Problem.NEEDS_CHANNEL;
    private BlockPos wrong;
    private int missing;

    private int nextScan;
    private int signal;
    private boolean signalKnown;
    private final List<ReactorInjectorBlockEntity> injectors = new ArrayList<>();
    private final List<ReactorCirculatorBlockEntity> circulators = new ArrayList<>();
    private final List<ReactorCouplingBlockEntity> couplings = new ArrayList<>();
    private double fins;
    private int nextInjector;

    private long sentSum, askedSum;
    private double usedSum, flowSum;
    private int ticks;
    private long sent, asked;
    private double used, flow;
    private int heatSignal = -1;
    private ReactorState lastState = ReactorState.OFF;
    private boolean strained;

    final ReactorView view = new ReactorView();

    public ReactorConsoleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        limit = new ReactorBoxes.Number(Component.translatable("create_bulwark.reactor.limit"), this,
                new ReactorBoxes.Front(12.9, 9, 16.05), this::mayOperate);
        limit.between(2, 20);
        limit.withFormatter(i -> i * 5 + "%");
        limit.setValue(20);
        behaviours.add(limit);
        control = new ReactorBoxes.Option<>(ReactorControl.class, Component.translatable("create_bulwark.reactor.control"), this,
                new ReactorBoxes.Front(12.9, 3.5, 16.05), this::mayOperate);
        behaviours.add(control);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            view.tick(level, axis(), stages, formed, handStop);
            if (formed && view.state().reacting()) {
                com.en001.bulwark.client.sound.MachineHum.run(this, BulwarkSounds.MACHINE_LOOP_HEAVY.get(), (float) view.level());
            }
            return;
        }
        if (level instanceof ServerLevel server) {
            tickServer(server);
        }
    }

    private void tickServer(ServerLevel server) {
        if (--nextScan <= 0) {
            nextScan = SCAN_TICKS;
            ReactorRules.tune(BulwarkConfig.get(BulwarkConfig.REACTOR_OUTPUT_SCALE), BulwarkConfig.get(BulwarkConfig.REACTOR_FUEL_SCALE),
                    BulwarkConfig.get(BulwarkConfig.REACTOR_HEAT_SCALE));
            scan(server);
        }
        if (problem == ReactorStructure.Problem.UNLOADED || formed && !vesselLoaded(server)) {
            return;
        }
        if (!formed) {
            core.coolOpen();
            report(server);
            return;
        }
        if (!signalKnown) {
            signal = readSignal(server);
            signalKnown = true;
        }
        ReactorControl mode = control.get();
        double set = limit.getValue() / 20.0;
        double coolant = 0;
        for (ReactorCirculatorBlockEntity c : circulators) {
            coolant += c.available();
        }
        long demand = 0;
        long[] requests = new long[couplings.size()];
        int[] priorities = new int[couplings.size()];
        Set<BlockPos> served = new HashSet<>();
        long now = server.getGameTime();
        for (int i = 0; i < requests.length; i++) {
            ReactorCouplingBlockEntity c = couplings.get(i);
            requests[i] = c.request(now, served);
            priorities[i] = c.priority().ordinal();
            demand += requests[i];
        }
        core.tick(new ReactorCore.Inputs(stages, mode.run(signal) && !handStop, mode.limit(set, signal), demand, fins, coolant,
                burnerHeat(server)), supply);
        draw(core.coolantUsed());
        deliver(now, demand, requests, priorities);
        usedSum += core.coolantUsed();
        flowSum += coolant;
        askedSum += Math.min(demand, core.fullOutput());
        report(server);
        server.blockEntityChanged(worldPosition);
    }

    private void deliver(long now, long demand, long[] requests, int[] priorities) {
        long give = Math.min(core.buffer(), demand);
        if (give <= 0) {
            return;
        }
        long[] shares = ReactorRules.split(give, requests, priorities);
        for (int i = 0; i < shares.length; i++) {
            if (shares[i] > 0) {
                sentSum += core.drain(couplings.get(i).send(shares[i], now));
            }
        }
    }

    private void draw(double amount) {
        double total = 0;
        for (ReactorCirculatorBlockEntity c : circulators) {
            total += c.available();
        }
        if (amount <= 0 || total <= 0) {
            return;
        }
        for (ReactorCirculatorBlockEntity c : circulators) {
            c.draw(amount * c.available() / total);
        }
    }

    private final ReactorCore.Supply supply = new ReactorCore.Supply() {
        @Override
        public FuelGrade take(FuelGrade preferred) {
            for (int pass = preferred == null ? 1 : 0; pass < 2; pass++) {
                for (int i = 0; i < injectors.size(); i++) {
                    ReactorInjectorBlockEntity in = injectors.get((nextInjector + i) % injectors.size());
                    FuelGrade g = in.takeFuel(pass == 0 ? preferred : null);
                    if (g != null) {
                        nextInjector = (nextInjector + i + 1) % injectors.size();
                        return g;
                    }
                }
            }
            return null;
        }

        @Override
        public boolean eject(FuelGrade grade) {
            for (ReactorInjectorBlockEntity in : injectors) {
                if (in.putSpent(grade)) {
                    return true;
                }
            }
            return false;
        }
    };

    private double burnerHeat(ServerLevel server) {
        BlockState below = ReactorLookup.state(server, axis().below(2));
        if (below == null) {
            return 0;
        }
        BlazeBurnerBlock.HeatLevel h = BlazeBurnerBlock.getHeatLevelOf(below);
        return h == BlazeBurnerBlock.HeatLevel.SEETHING ? ReactorRules.BURNER_SEETHING
                : h.isAtLeast(BlazeBurnerBlock.HeatLevel.FADING) ? ReactorRules.BURNER_WARM : 0;
    }

    private int readSignal(ServerLevel server) {
        return Math.max(server.getBestNeighborSignal(worldPosition), server.getBestNeighborSignal(axis().above(stages)));
    }

    public BlockPos axis() {
        return ReactorStructure.axis(worldPosition, facing());
    }

    private Direction facing() {
        return getBlockState().getValue(ReactorMountBlock.FACING);
    }

    private boolean vesselLoaded(ServerLevel server) {
        BlockPos a = axis();
        return server.hasChunk(a.getX() - 1 >> 4, a.getZ() - 1 >> 4) && server.hasChunk(a.getX() + 1 >> 4, a.getZ() - 1 >> 4)
                && server.hasChunk(a.getX() - 1 >> 4, a.getZ() + 1 >> 4) && server.hasChunk(a.getX() + 1 >> 4, a.getZ() + 1 >> 4);
    }

    private void scan(ServerLevel server) {
        ReactorStructure.Result r = ReactorStructure.check(worldPosition, facing(), p -> ReactorLookup.part(server, p));
        boolean news = r.problem() != problem || r.missing() != missing || !java.util.Objects.equals(r.at(), wrong);
        problem = r.problem();
        wrong = r.at();
        missing = r.missing();
        if (problem == ReactorStructure.Problem.UNLOADED) {
            forgetMachines();
            return;
        }
        if (r.complete()) {
            boolean grown = formed && stages != r.stages();
            boolean was = formed;
            stages = r.stages();
            formed = true;
            dress(server, facing());
            if (!was || grown) {
                signalKnown = false;
                news = true;
                AllSoundEvents.CONTRAPTION_ASSEMBLE.playOnServer(server, worldPosition, 0.8f, 0.8f);
            }
            findMachines(server);
        } else if (formed) {
            unform(server);
            news = true;
        } else {
            stages = Math.max(1, r.stages());
        }
        if (news) {
            sync();
        }
    }

    private void dress(ServerLevel server, Direction facing) {
        BlockPos axis = ReactorStructure.axis(worldPosition, facing);
        for (int y = -1; y <= stages; y++) {
            for (ReactorCell cell : ReactorCell.values()) {
                if (cell == ReactorCell.NONE) {
                    continue;
                }
                BlockPos p = axis.offset(cell.dx, y, cell.dz);
                BlockState s = ReactorLookup.state(server, p);
                if (s != null && s.getBlock() instanceof ReactorCasingBlock && s.getValue(ReactorCasingBlock.CELL) != cell
                        && ReactorLookup.of(server, p) instanceof ReactorConsoleBlockEntity other && other != this && other.formed()) {
                    continue;
                }
                BlockState want = s == null ? null : s.getBlock() instanceof ReactorCasingBlock
                        ? s.setValue(ReactorCasingBlock.CELL, cell).setValue(ReactorCasingBlock.LAYER, ReactorStructure.layer(y, stages))
                        : s.getBlock() instanceof ReactorCoreBlock ? s.setValue(ReactorCoreBlock.FORMED, true) : null;
                if (want != null && want != s) {
                    server.setBlock(p, want, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
    }

    private void undress(ServerLevel server, Direction facing) {
        BlockPos axis = ReactorStructure.axis(worldPosition, facing);
        for (int y = -1; y <= ReactorRules.MAX_STAGES; y++) {
            for (ReactorCell cell : ReactorCell.values()) {
                BlockPos p = axis.offset(cell.dx, y, cell.dz);
                BlockState s = cell == ReactorCell.NONE ? null : ReactorLookup.state(server, p);
                if (s != null && y <= stages && (s.getBlock() instanceof ReactorCasingBlock && s.getValue(ReactorCasingBlock.CELL) == cell
                        || s.getBlock() instanceof ReactorCoreBlock)) {
                    server.setBlock(p, s.getBlock().defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
    }

    private void unform(ServerLevel server) {
        boolean hot = core.temperature() > ReactorRules.IGNITION;
        formed = false;
        core.open();
        forgetMachines();
        undress(server, facing());
        AllSoundEvents.CONTRAPTION_DISASSEMBLE.playOnServer(server, worldPosition, 0.8f, 0.8f);
        if (hot) {
            play(server, axis(), BulwarkSounds.MACHINE_VENT.get(), 2f);
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, axis().getX() + 0.5, axis().getY() + 1.0,
                    axis().getZ() + 0.5, 60, 1.2, 0.8, 1.2, 0.08);
        }
    }

    private void forgetMachines() {
        injectors.clear();
        circulators.clear();
        couplings.clear();
        fins = 0;
    }

    private void findMachines(ServerLevel server) {
        forgetMachines();
        long now = server.getGameTime();
        for (ReactorStructure.Mount m : ReactorStructure.mounts(axis(), stages)) {
            BlockEntity be = FieldAccessService.loaded(server, m.pos());
            if (be == null || ReactorLookup.behind(server, m.pos(), m.out()) != this) {
                continue;
            }
            if (be instanceof BulwarkModuleBlockEntity module) {
                if (module.getBlockState().getBlock() instanceof BulwarkModuleBlock b && b.type() == ModuleType.RADIATOR_FINS
                        && !module.bulwark$connected(now) && ReactorLookup.beside(server, m.pos()) == this) {
                    fins += module.bulwark$health();
                }
                continue;
            }
            if (!be.getBlockState().hasProperty(ReactorMountBlock.FACING)
                    || be.getBlockState().getValue(ReactorMountBlock.FACING) != m.out()) {
                continue;
            }
            if (be instanceof ReactorInjectorBlockEntity i) {
                injectors.add(i);
            } else if (be instanceof ReactorCirculatorBlockEntity c) {
                circulators.add(c);
            } else if (be instanceof ReactorCouplingBlockEntity c) {
                couplings.add(c);
            }
        }
        fins = Math.min(fins, BulwarkConfig.get(BulwarkConfig.REACTOR_MAX_FINS));
        nextInjector = injectors.isEmpty() ? 0 : nextInjector % injectors.size();
    }

    void vesselChanged() {
        nextScan = 0;
    }

    void lookAgain() {
        if (!formed) {
            nextScan = Math.min(nextScan, 2);
        }
    }

    void signalChanged() {
        signalKnown = false;
    }

    void release(Direction facing) {
        if (formed && level instanceof ServerLevel server) {
            undress(server, facing);
            formed = false;
        }
    }

    public boolean mayOperate(Player player) {
        if (!(player instanceof ServerPlayer actor)) {
            return true;
        }
        if (!FieldAccessService.canBuild(actor, worldPosition)) {
            return false;
        }
        for (ReactorCouplingBlockEntity c : couplings) {
            BlockPos field = c.bulwark$core();
            if (field != null && FieldAccessService.loaded(actor.serverLevel(), field) instanceof com.en001.bulwark.core.BulwarkCoreHolder
                    && !FieldAccessService.mayEdit(actor.serverLevel(), field, actor)) {
                return false;
            }
        }
        return true;
    }

    public BlockEntity refusing(int computer) {
        if (level instanceof ServerLevel server) {
            for (ReactorCouplingBlockEntity c : couplings) {
                BlockPos field = c.bulwark$core();
                if (field != null && FieldAccessService.loaded(server, field) instanceof com.en001.bulwark.core.BulwarkCoreHolder holder
                        && holder instanceof BlockEntity be && !ComputerAccess.allowed(be, computer)) {
                    return be;
                }
            }
        }
        return null;
    }

    InteractionResult use(Player player) {
        if (level == null || level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!formed) {
            player.displayClientMessage(problemText(), true);
            return InteractionResult.SUCCESS;
        }
        if (!mayOperate(player)) {
            return InteractionResult.FAIL;
        }
        if (reset()) {
            player.displayClientMessage(Component.translatable("create_bulwark.reactor.reset"), true);
        } else {
            long now = level.getGameTime();
            if (handStop && now - handPulled < HAND_TICKS && now >= handPulled) {
                return InteractionResult.SUCCESS;
            }
            setHandStop(!handStop);
            handPulled = now;
            player.displayClientMessage(Component.translatable(handStop ? "create_bulwark.reactor.hand_stop"
                    : "create_bulwark.reactor.hand_start"), true);
        }
        return InteractionResult.SUCCESS;
    }

    public void setHandStop(boolean stop) {
        if (stop != handStop) {
            handStop = stop;
            if (level != null) {
                level.playSound(null, worldPosition, BulwarkSounds.MACHINE_LATCH.get(), SoundSource.BLOCKS, 1f, stop ? 0.8f : 1f);
            }
            sync();
        }
    }

    public boolean handStop() {
        return handStop;
    }

    public boolean reset() {
        boolean was = core.reset();
        if (was) {
            sync();
        }
        return was;
    }

    public double limit() {
        return limit.getValue() / 20.0;
    }

    public void setLimit(double share) {
        limit.setValue((int) Math.round(ReactorRules.clamp(share, 0.1, 1.0) * 20.0));
    }

    public ReactorControl control() {
        return control.get();
    }

    public boolean formed() {
        return formed;
    }

    public int stages() {
        return stages;
    }

    public ReactorCore core() {
        return core;
    }

    public ReactorView view() {
        return view;
    }

    int heatSignal() {
        return formed ? ReactorRules.comparator((core.temperature() - ReactorRules.AMBIENT) / (ReactorRules.TRIP - ReactorRules.AMBIENT)) : 0;
    }

    private void report(ServerLevel server) {
        int heat = heatSignal();
        if (heat != heatSignal) {
            heatSignal = heat;
            server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        double t = core.temperature();
        if (t >= ReactorRules.HOT && !strained && core.state() != ReactorState.TRIPPED) {
            strained = true;
            play(server, axis(), BulwarkSounds.MACHINE_STRAIN.get(), 1f);
        } else if (t < ReactorRules.HOT - 50) {
            strained = false;
        }
        boolean turned = core.state() != lastState;
        if (turned) {
            sound(server, lastState, core.state());
            lastState = core.state();
        }
        if (++ticks >= SYNC_TICKS || turned) {
            int n = Math.max(1, ticks);
            sent = sentSum / n;
            asked = askedSum / n;
            used = usedSum / n;
            flow = flowSum / n;
            sentSum = askedSum = 0;
            usedSum = flowSum = 0;
            ticks = 0;
            boolean moved = view.fill(this);
            if (moved || turned) {
                sendData();
            }
        }
    }

    private void sync() {
        view.fill(this);
        setChanged();
        sendData();
    }

    private void sound(ServerLevel server, ReactorState from, ReactorState to) {
        BlockPos head = axis().above(stages);
        switch (to) {
            case WARMING -> {
                if (!from.reacting()) {
                    play(server, head, BulwarkSounds.MACHINE_STARTUP.get(), 1f);
                }
            }
            case TRIPPED -> {
                play(server, head, BulwarkSounds.MACHINE_SCRAM.get(), 1f);
                play(server, head, BulwarkSounds.MACHINE_VENT.get(), 2f);
            }
            case LOCKED -> AllSoundEvents.DENY.playOnServer(server, worldPosition, 0.8f, 0.6f);
            case OFF, NO_FUEL -> {
                if (from.reacting() || from == ReactorState.WARMING) {
                    play(server, head, BulwarkSounds.MACHINE_SHUTDOWN.get(), 1f);
                }
            }
            default -> {
            }
        }
    }

    private static void play(ServerLevel server, BlockPos at, SoundEvent sound, float volume) {
        server.playSound(null, at, sound, SoundSource.BLOCKS, volume, 1f);
    }

    long sentAverage() {
        return sent;
    }

    long askedAverage() {
        return asked;
    }

    double coolantUsedAverage() {
        return used;
    }

    double coolantFlowAverage() {
        return flow;
    }

    double fins() {
        return fins;
    }

    int injectorCount() {
        return injectors.size();
    }

    int couplingCount() {
        return couplings.size();
    }

    public int fuelWaiting() {
        int n = 0;
        for (ReactorInjectorBlockEntity i : injectors) {
            n += i.fuelCount();
        }
        return n;
    }

    ReactorStructure.Problem problem() {
        return problem;
    }

    BlockPos wrong() {
        return wrong;
    }

    int missing() {
        return missing;
    }

    Component problemText() {
        return view.problemText(level, worldPosition);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean("Formed", formed);
        tag.putInt("Stages", stages);
        tag.putBoolean("HandStop", handStop);
        if (clientPacket) {
            view.write(tag);
        } else {
            tag.put("Core", core.save());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        formed = tag.getBoolean("Formed");
        stages = Math.max(1, Math.min(ReactorRules.MAX_STAGES, tag.getInt("Stages")));
        handStop = tag.getBoolean("HandStop");
        if (clientPacket) {
            view.read(tag);
        } else {
            core.load(tag.getCompound("Core"));
            lastState = core.state();
        }
    }

    public void pose(ReactorState state, double share, double temperature) {
        formed = true;
        stages = 1;
        view.pose(state, share, temperature);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2.0).expandTowards(0, ReactorRules.MAX_STAGES + 1.0, 0);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return view.goggles(tooltip, level, worldPosition, formed, handStop, isPlayerSneaking);
    }
}
