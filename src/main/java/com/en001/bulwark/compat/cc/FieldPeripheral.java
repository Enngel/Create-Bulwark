package com.en001.bulwark.compat.cc;

import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.core.Protocol;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.io.ComputerAccess;
import com.en001.bulwark.core.io.ComputerRequests;
import com.en001.bulwark.core.io.FieldLinks;
import com.en001.bulwark.core.io.FieldSignals;
import com.en001.bulwark.core.io.IoCommands;
import com.en001.bulwark.core.io.SectorBridge;
import dan200.computercraft.api.lua.IArguments;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.AttachedComputerSet;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class FieldPeripheral implements IPeripheral {
    public static final String TYPE = "bulwark_field";

    private static final Map<BlockEntity, WeakReference<FieldPeripheral>> BY_HOST = new WeakHashMap<>();
    private static final Set<FieldPeripheral> ACTIVE = ConcurrentHashMap.newKeySet();
    private static final Queue<Runnable> PENDING = new ConcurrentLinkedQueue<>();

    private final BlockEntity host;
    private final AttachedComputerSet computers = new AttachedComputerSet();
    private final FieldEvents events = new FieldEvents(computers);
    private final Map<Integer, Set<Long>> commanded = new HashMap<>();

    private FieldPeripheral(BlockEntity host) {
        this.host = host;
    }

    static FieldPeripheral of(BlockEntity be) {
        if (be.getLevel() == null || be.getLevel().isClientSide) {
            return null;
        }
        WeakReference<FieldPeripheral> known = BY_HOST.get(be);
        FieldPeripheral p = known == null ? null : known.get();
        if (p == null) {
            p = new FieldPeripheral(be);
            BY_HOST.put(be, new WeakReference<>(p));
        }
        return p;
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof FieldPeripheral f && f.host == host;
    }

    @Override
    public Object getTarget() {
        return host;
    }

    @Override
    public Set<String> getAdditionalTypes() {
        return host instanceof BulwarkCoreHolder ? Set.of("energy_storage") : Set.of();
    }

    @Override
    public void attach(IComputerAccess computer) {
        computers.add(computer);
        ACTIVE.add(this);
    }

    @Override
    public void detach(IComputerAccess computer) {
        computers.remove(computer);
        int id = computer.getID();
        PENDING.add(() -> {
            drop(id);
            if (!computers.hasComputers()) {
                ACTIVE.remove(this);
            }
        });
    }

    private void drop(int computer) {
        Set<Long> cores = commanded.remove(computer);
        if (cores != null && host.getLevel() instanceof ServerLevel sl) {
            for (long c : cores) {
                FieldLinks.commands(sl).clear(c, computer);
                rescan(sl, BlockPos.of(c));
            }
        }
    }

    private BlockPos corePos() {
        if (host instanceof BulwarkCoreHolder) {
            return host.getBlockPos();
        }
        return host.getLevel() != null && host instanceof BulwarkModule m && m.bulwark$connected(host.getLevel().getGameTime()) ? m.bulwark$core() : null;
    }

    private CoreAssembly assembly() {
        if (host.isRemoved() || !(host.getLevel() instanceof ServerLevel sl)) {
            return null;
        }
        if (host instanceof BulwarkCoreHolder h) {
            return h.bulwark$assembly();
        }
        BlockPos core = corePos();
        return core != null && sl.isLoaded(core) ? CoreAssembly.of(sl, core) : null;
    }

    private CoreAssembly require() throws LuaException {
        CoreAssembly a = assembly();
        if (a == null) {
            throw new LuaException("not connected to a shield generator");
        }
        return a;
    }

    private static void rescan(ServerLevel sl, BlockPos core) {
        if (sl.isLoaded(core)) {
            CoreAssembly a = CoreAssembly.of(sl, core);
            if (a != null) {
                a.ports().rescan(sl.getGameTime());
            }
        }
    }

    private boolean mayControl(IComputerAccess computer) {
        BlockPos core = corePos();
        return core != null && host.getLevel() instanceof ServerLevel sl
                && ComputerAccess.allowed(FieldAccessService.loaded(sl, core), computer.getID());
    }

    private void needsControl(IComputerAccess computer) throws LuaException {
        require();
        if (!mayControl(computer)) {
            throw new LuaException("computer " + computer.getID() + " may not do this: call requestControl() and let the field's owner allow it in chat");
        }
    }

    @LuaFunction(mainThread = true)
    public final boolean canControl(IComputerAccess computer) {
        return mayControl(computer);
    }

    @LuaFunction(mainThread = true)
    public final String requestControl(IComputerAccess computer) throws LuaException {
        BlockEntity core = coreEntity();
        return ComputerAccess.allowed(core, computer.getID()) ? "allowed"
                : FieldReadings.name(ComputerRequests.ask((ServerLevel) core.getLevel(), core, host.getBlockPos(), computer.getID()));
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getStatus(IComputerAccess computer) {
        return FieldReadings.status(assembly(), (ServerLevel) host.getLevel(), corePos(), mayControl(computer));
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getModules() throws LuaException {
        return FieldReadings.modules(require());
    }

    @LuaFunction(mainThread = true)
    public final boolean isConnected() {
        return assembly() != null;
    }

    @LuaFunction(mainThread = true)
    public final boolean isLinked() {
        CoreAssembly a = assembly();
        return a != null && a.linked();
    }

    @LuaFunction(mainThread = true)
    public final String getState() {
        CoreAssembly a = assembly();
        return a == null ? "disconnected" : a.state().name().toLowerCase(Locale.ROOT);
    }

    @LuaFunction(mainThread = true)
    public final double getIntegrity() throws LuaException {
        return require().integrity();
    }

    @LuaFunction(mainThread = true)
    public final double getMaxIntegrity() throws LuaException {
        return require().maxIntegrity();
    }

    @LuaFunction(mainThread = true)
    public final double getIntegrityPercent() throws LuaException {
        return require().integrityFraction() * 100.0;
    }

    @LuaFunction(mainThread = true)
    public final double getTemperature() throws LuaException {
        return require().temperature();
    }

    @LuaFunction(mainThread = true)
    public final String getHeatBand() throws LuaException {
        return require().band().name().toLowerCase(Locale.ROOT);
    }

    @LuaFunction(mainThread = true)
    public final double getFieldCharge() throws LuaException {
        return require().fcStored();
    }

    @LuaFunction(mainThread = true)
    public final double getFieldChargeCapacity() throws LuaException {
        return require().fcCapacity();
    }

    @LuaFunction(mainThread = true)
    public final double getFieldChargeIncome() throws LuaException {
        return require().fcIncome() * 20.0;
    }

    @LuaFunction(mainThread = true)
    public final double getResonance() throws LuaException {
        return require().resonance();
    }

    @LuaFunction(mainThread = true)
    public final String getStyle() throws LuaException {
        return require().styleId();
    }

    @LuaFunction(mainThread = true)
    public final String getShieldType() throws LuaException {
        return require().shape().typeId();
    }

    @LuaFunction(mainThread = true)
    public final String getPerk() throws LuaException {
        return FieldReadings.perk(require());
    }

    @LuaFunction(mainThread = true)
    public final double getPerkLevel() throws LuaException {
        CoreAssembly a = require();
        net.minecraft.world.level.Level level = host.getLevel();
        return level == null ? 0 : a.perkShown(level.getGameTime());
    }

    @LuaFunction(mainThread = true)
    public final double getSize() throws LuaException {
        return require().shape().sizeScale();
    }

    @LuaFunction(mainThread = true)
    public final int getHits() throws LuaException {
        return require().hits();
    }

    @LuaFunction(mainThread = true)
    public final int getCollapses() throws LuaException {
        return require().totalCollapses();
    }

    @LuaFunction(mainThread = true)
    public final double getLockoutRemaining() throws LuaException {
        return require().lockoutRemaining() / 20.0;
    }

    @LuaFunction(mainThread = true)
    public final int getModuleCount() throws LuaException {
        return require().moduleCount();
    }

    @LuaFunction(mainThread = true)
    public final boolean isHostileDetected() throws LuaException {
        CoreAssembly a = require();
        return host.getLevel() instanceof ServerLevel sl && a.hostileDetected(sl);
    }

    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getDamageLog(IComputerAccess computer) throws LuaException {
        List<Map<String, Object>> out = new ArrayList<>();
        boolean own = mayControl(computer);
        for (CoreAssembly.LogEntry e : require().log()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("tick", e.tick());
            row.put("type", e.type());
            row.put("damage", (double) e.damage());
            row.put("leaked", e.leaked());
            row.put("sector", e.sector() >= 0 ? com.en001.bulwark.core.SectorModel.IDS[e.sector()] : "");
            row.put("source", own ? e.source() : "");
            out.add(row);
        }
        return out;
    }

    @LuaFunction(mainThread = true)
    public final Object getSectors() throws LuaException {
        return SectorBridge.sectors(require());
    }

    @LuaFunction(mainThread = true)
    public final Object getPassage(IComputerAccess computer) throws LuaException {
        needsControl(computer);
        PassageRules r = PassageStore.get(coreEntity());
        return r == null ? null : r.encode();
    }

    @LuaFunction(mainThread = true)
    public final void setPassage(IComputerAccess computer, IArguments args) throws LuaException {
        needsControl(computer);
        BlockEntity core = coreEntity();
        String text = args.optString(0).orElse(null);
        if (text == null || text.isBlank()) {
            PassageStore.set(core, null);
            return;
        }
        java.util.List<String> bad = PassageRules.unknownParts(text);
        if (!bad.isEmpty()) {
            throw new LuaException("unknown passage setting: " + String.join(", ", bad)
                    + " (categories: players, hostile, passive, villagers, items, xp, projectiles, vehicles, contraptions,"
                    + " falling_blocks, tnt; gates: pass, block, in_only, out_only; speeds: in, out, walk; allies=pass|rules)");
        }
        PassageRules own = PassageStore.get(core);
        PassageRules next = (own != null ? own : PassageStore.baseRules()).with(text);
        if (own == null || !next.encode().equals(own.encode())) {
            PassageStore.set(core, next);
        }
    }

    @LuaFunction(mainThread = true)
    public final String getProtocol() throws LuaException {
        return require().protocol().id();
    }

    @LuaFunction(mainThread = true)
    public final String getActiveProtocol() throws LuaException {
        return require().protocolNow().id();
    }

    @LuaFunction(mainThread = true)
    public final void setProtocol(IComputerAccess computer, String id) throws LuaException {
        needsControl(computer);
        Protocol p = Protocol.parse(id, null);
        if (p == null) {
            throw new LuaException("unknown protocol: " + id + " (balanced, conservation, fortify, recovery, automatic)");
        }
        CoreAssembly a = require();
        if (a.protocol() != p) {
            a.setProtocol(p);
            coreEntity().setChanged();
        }
    }

    @LuaFunction(mainThread = true)
    public final Object getSecondsToFall() throws LuaException {
        double s = require().secondsToFall();
        return s < 0 ? null : s;
    }

    @LuaFunction(mainThread = true)
    public final Object getSecondsToOverheat() throws LuaException {
        double s = require().secondsToOverheat();
        return s < 0 ? null : s;
    }

    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getCells() throws LuaException {
        return FieldReadings.cells(coreEntity().getBlockPos(), (ServerLevel) host.getLevel());
    }

    @LuaFunction(mainThread = true)
    public final double getPower() throws LuaException {
        return require().power();
    }

    @LuaFunction(mainThread = true)
    public final void setPower(IComputerAccess computer, double power) throws LuaException {
        needsControl(computer);
        if (!Double.isFinite(power) || power < 0.5 || power > 3.0) {
            throw new LuaException("power must be between 0.5 and 3.0");
        }
        CoreAssembly a = require();
        if (Math.abs(a.power() - power) > 1.0e-9) {
            a.setPower(power);
            coreEntity().setChanged();
        }
    }

    @LuaFunction(mainThread = true)
    public final double getUpkeep() throws LuaException {
        return require().upkeep();
    }

    @LuaFunction(mainThread = true)
    public final double getEnergyPaid() throws LuaException {
        return require().energyActualPaid();
    }

    @LuaFunction(mainThread = true)
    public final double getEnergyFunded() throws LuaException {
        return require().energyFunded();
    }

    private BlockEntity coreEntity() throws LuaException {
        require();
        BlockPos core = corePos();
        BlockEntity be = core == null || host.getLevel() == null ? null : host.getLevel().getBlockEntity(core);
        if (be == null) {
            throw new LuaException("not connected to a shield generator");
        }
        return be;
    }

    @LuaFunction(mainThread = true)
    public final double getEnergy() {
        CoreAssembly a = assembly();
        return a == null ? 0 : a.feStored();
    }

    @LuaFunction(mainThread = true)
    public final double getEnergyCapacity() {
        CoreAssembly a = assembly();
        return a == null ? 0 : a.feCapacity();
    }

    @LuaFunction(mainThread = true)
    public final Object getEnergyReserve() throws LuaException {
        double seconds = require().reserveSeconds();
        return Double.isFinite(seconds) ? seconds : null;
    }

    @LuaFunction
    public final List<String> getStyles() {
        return FieldLinks.styles();
    }

    @LuaFunction
    public final List<String> getShieldTypes() {
        return FieldLinks.types().stream().filter(id -> !com.en001.bulwark.shape.ShieldTypes.disabled(id)).toList();
    }

    private interface Edit {
        void apply(IoCommands cmd, long core, int computer);
    }

    private void command(IComputerAccess computer, Edit edit) throws LuaException {
        needsControl(computer);
        BlockPos core = corePos();
        ServerLevel sl = (ServerLevel) host.getLevel();
        IoCommands commands = FieldLinks.commands(sl);
        IoCommands.Command before = commands.of(core.asLong(), computer.getID());
        edit.apply(commands, core.asLong(), computer.getID());
        commanded.computeIfAbsent(computer.getID(), k -> new HashSet<>()).add(core.asLong());
        if (!commands.of(core.asLong(), computer.getID()).asks(before)) {
            rescan(sl, core);
        }
    }

    @LuaFunction(mainThread = true)
    public final void setStandby(IComputerAccess computer, boolean standby) throws LuaException {
        command(computer, (cmd, core, id) -> cmd.standby(core, id, standby));
    }

    @LuaFunction(mainThread = true)
    public final void setSize(IComputerAccess computer, IArguments args) throws LuaException {
        double size = args.optFiniteDouble(0).orElse(Double.NaN);
        if (!Double.isNaN(size) && (size < 0.5 || size > 3.0)) {
            throw new LuaException("size must be between 0.5 and 3.0");
        }
        double s = Double.isNaN(size) ? size : Math.round(size * 20.0) / 20.0;
        command(computer, (cmd, core, id) -> cmd.size(core, id, s));
    }

    @LuaFunction(mainThread = true)
    public final void setStyle(IComputerAccess computer, IArguments args) throws LuaException {
        String id = resolve(com.en001.bulwark.visual.StyleIds.canonical(args.optString(0).orElse(null)), FieldLinks.styles(), "style");
        command(computer, (cmd, core, c) -> cmd.style(core, c, id));
    }

    @LuaFunction(mainThread = true)
    public final void setShieldType(IComputerAccess computer, IArguments args) throws LuaException {
        String id = resolve(args.optString(0).orElse(null), FieldLinks.types(), "shield type");
        if (id != null && com.en001.bulwark.shape.ShieldTypes.disabled(id)) {
            throw new LuaException("shield type " + id + " is disabled for now (see getShieldTypes)");
        }
        command(computer, (cmd, core, c) -> cmd.type(core, c, id));
    }

    @LuaFunction(mainThread = true)
    public final void setSideOpen(IComputerAccess computer, String side, boolean open) throws LuaException {
        int i = side(side);
        command(computer, (cmd, core, id) -> cmd.gate(core, id, i, open));
    }

    @LuaFunction(mainThread = true)
    public final boolean boostSide(IComputerAccess computer, String side) throws LuaException {
        int i = side(side);
        needsControl(computer);
        return require().boostSector(i);
    }

    private static int side(String name) throws LuaException {
        int i = FieldReadings.side(name);
        if (i < 0) {
            throw new LuaException("unknown side: " + name + " (fore, aft, port, starboard, top, bottom)");
        }
        return i;
    }

    @LuaFunction(mainThread = true)
    public final void clearCommands(IComputerAccess computer) throws LuaException {
        command(computer, IoCommands::clear);
    }

    private static String resolve(String given, List<String> allowed, String what) throws LuaException {
        if (given == null || given.isEmpty()) {
            return null;
        }
        String full = given.contains(":") ? given : "create_bulwark:" + given;
        if (!allowed.contains(full)) {
            throw new LuaException("unknown " + what + ": " + given);
        }
        return full;
    }

    static void tickAll() {
        Runnable r;
        while ((r = PENDING.poll()) != null) {
            r.run();
        }
        for (FieldPeripheral p : ACTIVE) {
            p.poll();
        }
    }

    private void poll() {
        if (!computers.hasComputers() || !(host.getLevel() instanceof ServerLevel sl)) {
            return;
        }
        BlockPos at = corePos();
        BlockEntity core = at == null ? null : FieldAccessService.loaded(sl, at);
        events.poll(assembly(), core, sl);
        if (core != null && !commanded.isEmpty() && sl.getGameTime() % 20 == 0) {
            for (int id : commanded.keySet().toArray(Integer[]::new)) {
                if (!ComputerAccess.allowed(core, id)) {
                    drop(id);
                }
            }
        }
    }

    static void hear(ServerLevel level, BlockPos core, FieldSignals.Signal signal) {
        for (FieldPeripheral p : ACTIVE) {
            if (p.host.getLevel() == level && core.equals(p.corePos())) {
                CoreAssembly a = p.assembly();
                if (a != null) {
                    p.events.hear(a, signal);
                }
            }
        }
    }

    static void clearAll() {
        ACTIVE.clear();
        PENDING.clear();
        BY_HOST.clear();
    }
}
