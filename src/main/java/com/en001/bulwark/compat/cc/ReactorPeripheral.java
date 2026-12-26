package com.en001.bulwark.compat.cc;

import com.en001.bulwark.content.reactor.FuelGrade;
import com.en001.bulwark.content.reactor.ReactorConsoleBlockEntity;
import com.en001.bulwark.content.reactor.ReactorCore;
import com.en001.bulwark.core.io.ComputerRequests;
import com.en001.bulwark.registry.ReactorRegistry;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class ReactorPeripheral implements IPeripheral {
    public static final String TYPE = "bulwark_reactor";
    private static final Map<ReactorConsoleBlockEntity, ReactorPeripheral> BY_HOST = new WeakHashMap<>();

    private final ReactorConsoleBlockEntity host;

    private ReactorPeripheral(ReactorConsoleBlockEntity host) {
        this.host = host;
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterCapabilitiesEvent.class, e -> e.registerBlockEntity(PeripheralCapability.get(),
                ReactorRegistry.CONSOLE_BE.get(), (be, side) -> of(be)));
    }

    private static ReactorPeripheral of(ReactorConsoleBlockEntity be) {
        return be.getLevel() == null || be.getLevel().isClientSide ? null : BY_HOST.computeIfAbsent(be, ReactorPeripheral::new);
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof ReactorPeripheral r && r.host == host;
    }

    @Override
    public Object getTarget() {
        return host;
    }

    private ReactorCore core() throws LuaException {
        if (host.isRemoved()) {
            throw new LuaException("The reactor console is gone");
        }
        return host.core();
    }

    private void needsControl(IComputerAccess computer) throws LuaException {
        core();
        if (host.refusing(computer.getID()) != null) {
            throw new LuaException("computer " + computer.getID() + " may not do this: call requestControl() and let the owner of the field this reactor feeds allow it in chat");
        }
    }

    @LuaFunction(mainThread = true)
    public final boolean canControl(IComputerAccess computer) {
        return !host.isRemoved() && host.refusing(computer.getID()) == null;
    }

    @LuaFunction(mainThread = true)
    public final String requestControl(IComputerAccess computer) throws LuaException {
        core();
        BlockEntity field = host.refusing(computer.getID());
        return field == null ? "allowed"
                : FieldReadings.name(ComputerRequests.ask((ServerLevel) field.getLevel(), field, host.getBlockPos(), computer.getID()));
    }

    @LuaFunction(mainThread = true)
    public final boolean isFormed() {
        return !host.isRemoved() && host.formed();
    }

    @LuaFunction(mainThread = true)
    public final String getState() throws LuaException {
        return core().state().id();
    }

    @LuaFunction(mainThread = true)
    public final double getTemperature() throws LuaException {
        return core().temperature();
    }

    @LuaFunction(mainThread = true)
    public final double getLevel() throws LuaException {
        return core().level();
    }

    @LuaFunction(mainThread = true)
    public final long getOutput() throws LuaException {
        core();
        return host.view().sent();
    }

    @LuaFunction(mainThread = true)
    public final long getMaxOutput() throws LuaException {
        return core().fullOutput();
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getFuel() throws LuaException {
        Map<String, Object> out = new LinkedHashMap<>();
        FuelGrade g = core().grade();
        out.put("grade", g == null ? "none" : g.id());
        out.put("charge", core().chargeShare());
        out.put("waiting", host.fuelWaiting());
        out.put("blocked", core().spentBlocked());
        return out;
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getCoolant() throws LuaException {
        core();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("used", host.view().coolantUsed());
        out.put("flow", host.view().coolantFlow());
        return out;
    }

    @LuaFunction(mainThread = true)
    public final double getFouling() throws LuaException {
        return core().fouling();
    }

    @LuaFunction(mainThread = true)
    public final double getLimit() throws LuaException {
        core();
        return host.limit();
    }

    @LuaFunction(mainThread = true)
    public final void setLimit(IComputerAccess computer, double share) throws LuaException {
        needsControl(computer);
        if (!Double.isFinite(share)) {
            throw new LuaException("Expected a number from 0.1 to 1");
        }
        host.setLimit(share);
    }

    @LuaFunction(mainThread = true)
    public final void scram(IComputerAccess computer) throws LuaException {
        needsControl(computer);
        host.setHandStop(true);
    }

    @LuaFunction(mainThread = true)
    public final void start(IComputerAccess computer) throws LuaException {
        needsControl(computer);
        host.setHandStop(false);
    }

    @LuaFunction(mainThread = true)
    public final boolean isScrammed() throws LuaException {
        core();
        return host.handStop();
    }

    @LuaFunction(mainThread = true)
    public final boolean reset(IComputerAccess computer) throws LuaException {
        needsControl(computer);
        return host.reset();
    }
}
