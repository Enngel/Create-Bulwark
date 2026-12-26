package com.en001.bulwark.content.generator;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.client.GoggleText;
import com.en001.bulwark.content.anchor.AnchorSeats;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.GeneratorClass;
import com.en001.bulwark.field.BulwarkFieldEngine;
import com.en001.bulwark.field.ShieldSizing;
import com.en001.bulwark.registry.GeneratorRegistry;
import com.en001.bulwark.shape.ShapeServer;
import com.en001.bulwark.shape.ShipMeasure;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;
import java.util.UUID;

public class BulwarkGeneratorBlockEntity extends BlockEntity implements BulwarkCoreHolder, GeneratorClass.Source, ShieldSizing,
        IHaveGoggleInformation {
    private final CoreAssembly assembly = new CoreAssembly();
    private boolean active;
    private boolean announced;
    private long lastServerTick = Long.MIN_VALUE;
    private int burnLeft;
    private final ItemStackHandler fuel = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return GeneratorFuel.burnTicks(stack) > 0;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (level != null && !level.isClientSide()) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    };
    private final IEnergyStorage energy = new EnergyInput();
    private final IItemHandler fuelAccess = GeneratorFuel.access(() -> liveController() ? fuel : null);

    public float visualAngle;
    public double visualTime = -1;

    private int partSignal;
    private long partSignalTick = -100;

    private final AnchorSeats anchorSeats = new AnchorSeats();
    private UUID linkId;

    public BulwarkGeneratorBlockEntity(BlockPos pos, BlockState state) {
        this(GeneratorRegistry.GENERATOR_BE.get(), pos, state);
    }

    protected BulwarkGeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        bindClass(state);
    }

    public AnchorSeats anchorSeats() {
        return anchorSeats;
    }

    public UUID linkId() {
        return linkId;
    }

    public UUID linkIdOrCreate() {
        if (linkId == null) {
            linkId = UUID.randomUUID();
            setChanged();
        }
        return linkId;
    }

    public boolean ticking(long now) {
        return lastServerTick >= now - 2 && lastServerTick <= now;
    }

    protected void refuel(ServerLevel level, long now) {
        burnFuel(now);
    }

    protected boolean switchedOn(int signal) {
        return signal > 0;
    }

    protected boolean mayProject(ServerLevel level, ServerSubLevel ship) {
        return true;
    }

    private void bindClass(BlockState state) {
        if (state.getBlock() instanceof BulwarkGeneratorBlock b) {
            assembly.bindClass(b.generatorClass());
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        bindClass(state);
    }

    @Override
    public GeneratorClass bulwark$generatorClass() {
        return getBlockState().getBlock() instanceof BulwarkGeneratorBlock b ? b.generatorClass() : null;
    }

    @Override
    public CoreAssembly bulwark$assembly() {
        return assembly;
    }

    @Override
    public ShieldSizing.Settings bulwark$sizingSettings() {
        boolean onShip = level instanceof ServerLevel server && ShipMeasure.findSubLevel(server, worldPosition) != null;
        return assembly.sizingSettings(onShip);
    }

    @Override
    public void bulwark$setBaseSize(boolean onShip, float size) {
        if (!(level instanceof ServerLevel) || !Float.isFinite(size)) {
            return;
        }
        ShieldSizing.Settings current = bulwark$sizingSettings();
        if (current.onShip() != onShip || current.maximum() <= 0) {
            return;
        }
        assembly.setClassRadius(onShip ? size : Math.max(1.0, size));
        setChanged();
    }

    @Override
    public boolean bulwark$isActive() {
        return active;
    }

    @Override
    public void bulwark$deactivate(ServerLevel level) {
        setActive(level, false);
    }

    public IEnergyStorage energyStorage() {
        return energy;
    }

    public ItemStackHandler fuelSlot() {
        return fuel;
    }

    public IItemHandler fuelAccess() {
        return fuelAccess;
    }

    public int burnLeft() {
        return burnLeft;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BulwarkGeneratorBlockEntity be) {
        if (level instanceof ServerLevel server) {
            be.tickServer(server);
        }
    }

    void tickServer(ServerLevel level) {
        long now = level.getGameTime();
        if (now == lastServerTick) {
            return;
        }
        lastServerTick = now;
        if (!announced) {
            announced = true;
            BulwarkFieldEngine.changed(level);
        }
        refuel(level, now);
        if (assembly.preRefresh(this, this, level)) {
            return;
        }
        int signal = assembly.generatorControlSignal(Math.max(level.getBestNeighborSignal(worldPosition), partSignal(level)));
        boolean running = switchedOn(signal);
        ServerSubLevel ship = ShipMeasure.findSubLevel(level, worldPosition);
        ShapeServer shape = assembly.shape();
        GeneratorClass cls = bulwark$generatorClass();
        boolean shaped = false;
        if (cls != null) {
            shape.setGroundLimits(cls.minRadius(), cls.maxRadius());
            shaped = shape.update(worldPosition, level, ship, assembly.classRadius(), assembly.shipClearance()) && mayProject(level, ship);
        }
        boolean powered = assembly.tickEnergy(this, running && shaped, shape.area());
        setActive(level, running && shaped && powered);
        assembly.postRefresh(this, this, level);
        assembly.gyroscope(level, ship);
        if (now % 20 == 0 && anchorSeats.shown(now)) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void setActive(ServerLevel level, boolean on) {
        if (on == active) {
            return;
        }
        active = on;
        BlockState state = getBlockState();
        if (state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT) != on) {
            level.setBlock(worldPosition, state.setValue(BlockStateProperties.LIT, on), Block.UPDATE_CLIENTS);
        }
        BulwarkFieldEngine.changed(level);
        setChanged();
    }

    private void burnFuel(long now) {
        int perBurnTick = BulwarkConfig.get(BulwarkConfig.FUEL_FE_PER_BURN_TICK);
        int maxPerTick = BulwarkConfig.get(BulwarkConfig.FUEL_BURN_TICKS_PER_TICK);
        if (perBurnTick <= 0 || maxPerTick <= 0 || !assembly.energyRule()) {
            return;
        }
        for (int burned = 0; burned < maxPerTick; burned++) {
            if (burnLeft <= 0) {
                ItemStack stack = fuel.getStackInSlot(0);
                int ticks = GeneratorFuel.burnTicks(stack);
                if (ticks <= 0 || assembly.feCapacity() - assembly.feStored() < perBurnTick) {
                    return;
                }
                ItemStack remainder = stack.getCraftingRemainingItem();
                fuel.extractItem(0, 1, false);
                if (!remainder.isEmpty() && fuel.getStackInSlot(0).isEmpty()) {
                    fuel.setStackInSlot(0, remainder);
                }
                burnLeft = ticks;
            }
            if (assembly.acceptFe(perBurnTick, true, false, now) < perBurnTick) {
                return;
            }
            assembly.acceptFe(perBurnTick, false, false, now);
            burnLeft--;
        }
    }

    public int partSignal(Level level) {
        GeneratorClass cls = bulwark$generatorClass();
        if (cls == null || cls.footprint().single() || level == null) {
            return 0;
        }
        long now = level.getGameTime();
        if (now >= partSignalTick + 4 || now < partSignalTick) {
            partSignalTick = now;
            partSignal = GeneratorPartBlock.outsideSignal(level, getBlockPos(), cls);
        }
        return partSignal;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide()) {
            com.en001.bulwark.client.ClientFields.add(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        forget();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        forget();
    }

    private void forget() {
        if (level instanceof ServerLevel server) {
            BulwarkFieldEngine.changed(server);
        } else if (level != null && level.isClientSide()) {
            com.en001.bulwark.client.ClientFields.remove(this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("create_bulwark", assembly.save());
        tag.putBoolean("Active", active);
        tag.putInt("BurnLeft", burnLeft);
        tag.put("Fuel", fuel.serializeNBT(registries));
        if (linkId != null) {
            tag.putUUID("LinkId", linkId);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("create_bulwark")) {
            assembly.load(tag.getCompound("create_bulwark"));
        }
        active = tag.getBoolean("Active");
        burnLeft = Math.max(0, tag.getInt("BurnLeft"));
        if (tag.contains("Fuel")) {
            fuel.deserializeNBT(registries, tag.getCompound("Fuel"));
        }
        linkId = tag.hasUUID("LinkId") ? tag.getUUID("LinkId") : null;
        anchorSeats.read(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("Active", active);
        tag.putInt("BurnLeft", burnLeft);
        tag.put("Fuel", fuel.serializeNBT(registries));
        anchorSeats.write(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean shown = GoggleText.core(worldPosition, tooltip, isPlayerSneaking);
        if (shown && anchorSeats.count() > 0) {
            GoggleText.anchorsServed(tooltip, anchorSeats, bulwark$generatorClass());
        }
        return shown;
    }

    private boolean liveController() {
        return level instanceof ServerLevel server && FieldAccessService.loaded(server, worldPosition) == this;
    }

    private final class EnergyInput implements IEnergyStorage {
        private boolean connected() {
            return liveController() && assembly.energyRule();
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            return connected() ? assembly.acceptFe(amount, simulate, true, level.getGameTime()) : 0;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return connected() ? (int) Math.min(Integer.MAX_VALUE, Math.max(0, Math.round(assembly.feStored()))) : 0;
        }

        @Override
        public int getMaxEnergyStored() {
            return connected() ? (int) Math.min(Integer.MAX_VALUE, Math.max(0, Math.round(assembly.feCapacity()))) : 0;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return connected() && assembly.canAcceptFe(true, level.getGameTime());
        }
    }
}
