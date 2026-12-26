package com.en001.bulwark.content.energy;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.ModuleLink;
import com.en001.bulwark.content.module.ModuleLinks;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.EmergencyRules;
import com.en001.bulwark.registry.BulwarkRegistry;
import com.en001.bulwark.registry.BulwarkSounds;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.gui.AllIcons;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class EmergencyRackBlockEntity extends SmartBlockEntity implements BulwarkModule, IHaveGoggleInformation, Clearable {
    public static final int SLOTS = 4;
    private static final double NONE = -1;
    private static final int STEPS = 20;

    public enum Mode implements INamedIconOptions {
        BOTH(AllIcons.I_ACTIVE), SHIELD(AllIcons.I_FX_FIELD_ON), POWER(AllIcons.I_FULL_REQUESTS), STORE(AllIcons.I_PAUSE);

        private final AllIcons icon;

        Mode(AllIcons icon) {
            this.icon = icon;
        }

        public boolean savesField() {
            return this == BOTH || this == SHIELD;
        }

        public boolean feeds() {
            return this == BOTH || this == POWER;
        }

        @Override
        public AllIcons getIcon() {
            return icon;
        }

        @Override
        public String getTranslationKey() {
            return "create_bulwark.emergency_rack.mode." + name().toLowerCase(Locale.ROOT);
        }
    }

    private final double[] cells = {NONE, NONE, NONE, NONE};
    private ScrollOptionBehaviour<Mode> mode;
    private boolean remote;
    private final ModuleLink link = new ModuleLink();
    private int sent = -1;
    private boolean feeding;
    private int feedSlot = -1;
    public final float[] shown = new float[SLOTS];
    public final long[] firedAt = new long[SLOTS];
    private int firedSlot = -1, fireCount;

    public EmergencyRackBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        Arrays.fill(firedAt, Long.MIN_VALUE / 2);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        mode = new ScrollOptionBehaviour<>(Mode.class, Component.translatable("create_bulwark.emergency_rack.mode"), this,
                new CenteredSideValueBoxTransform((state, dir) -> dir == state.getValue(EmergencyRackBlock.FACING).getOpposite())) {
            @Override
            public void setValueSettings(net.minecraft.world.entity.player.Player player, ValueSettings settings, boolean ctrl) {
                if (!(level instanceof ServerLevel sl) || player instanceof net.minecraft.server.level.ServerPlayer p
                        && com.en001.bulwark.core.FieldAccessService.mayEditModule(sl, worldPosition, p)) {
                    super.setValueSettings(player, settings, ctrl);
                }
            }
        };
        behaviours.add(mode);
    }

    public Mode mode() {
        return mode == null ? Mode.BOTH : mode.get();
    }

    public boolean remote() {
        return remote;
    }

    public static double capacity() {
        return Math.max(1, BulwarkConfig.get(BulwarkConfig.EMERGENCY_CELL_FC));
    }

    public static boolean isCell(ItemStack stack) {
        return stack.is(BulwarkRegistry.EMERGENCY_CELL.get()) || stack.is(BulwarkRegistry.SPENT_EMERGENCY_CELL.get());
    }

    public boolean has(int slot) {
        return cells[slot] >= 0;
    }

    public double charge(int slot) {
        return Math.max(0, cells[slot]);
    }

    public float fill(int slot) {
        return (float) Math.min(1, charge(slot) / capacity());
    }

    private boolean full(int slot) {
        return cells[slot] >= capacity() - 1.0e-6;
    }

    public int fullSlot() {
        for (int i = 0; i < SLOTS; i++) {
            if (full(i)) {
                return i;
            }
        }
        return -1;
    }

    public int comparator() {
        int n = 0;
        for (int i = 0; i < SLOTS; i++) {
            n += full(i) ? 1 : 0;
        }
        return n == 0 ? 0 : 3 + n * 3;
    }

    private ItemStack item(int slot) {
        return !has(slot) ? ItemStack.EMPTY : new ItemStack(full(slot) ? BulwarkRegistry.EMERGENCY_CELL.get() : BulwarkRegistry.SPENT_EMERGENCY_CELL.get());
    }

    private boolean put(int slot, ItemStack stack) {
        if (has(slot) || !isCell(stack)) {
            return false;
        }
        cells[slot] = stack.is(BulwarkRegistry.EMERGENCY_CELL.get()) ? capacity() : 0;
        changed();
        return true;
    }

    boolean insertByHand(ItemStack stack) {
        for (int i = 0; i < SLOTS; i++) {
            if (put(i, stack)) {
                play(BulwarkSounds.EMERGENCY_CELL_IN.get(), 0.9f, 1.0f);
                return true;
            }
        }
        return false;
    }

    ItemStack takeByHand() {
        int slot = -1;
        for (int i = SLOTS - 1; i >= 0; i--) {
            if (has(i) && (slot < 0 || full(i) && !full(slot))) {
                slot = i;
            }
        }
        return slot < 0 ? ItemStack.EMPTY : take(slot);
    }

    private ItemStack take(int slot) {
        ItemStack out = item(slot);
        cells[slot] = NONE;
        changed();
        play(BulwarkSounds.EMERGENCY_CELL_OUT.get(), 0.9f, 1.0f);
        return out;
    }

    void discharge(int slot, long now) {
        cells[slot] = 0;
        firedSlot = slot;
        fireCount++;
        changed();
        if (level instanceof ServerLevel sl) {
            play(BulwarkSounds.EMERGENCY_DISCHARGE.get(), 2.0f, 1.0f);
            sl.sendParticles(ParticleTypes.CLOUD, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5,
                    10, 0.3, 0.05, 0.3, 0.05);
        }
    }

    void received(long now) {
        if (level instanceof ServerLevel sl) {
            play(BulwarkSounds.EMERGENCY_LINK_RECEIVE.get(), 1.0f, 1.0f);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5, worldPosition.getY() + 0.9, worldPosition.getZ() + 0.5,
                    20, 0.35, 0.2, 0.35, 0.1);
        }
    }

    private void changed() {
        setChanged();
        sync(true);
        if (level != null) {
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    void toggleRemote(Player player) {
        remote = !remote;
        changed();
        play(BulwarkSounds.MACHINE_LATCH.get(), 0.8f, remote ? 1.1f : 0.9f);
        if (player != null) {
            player.displayClientMessage(Component.translatable("create_bulwark.emergency_rack." + (remote ? "linked" : "local"))
                    .withStyle(remote ? ChatFormatting.AQUA : ChatFormatting.GOLD), true);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        long now = sl.getGameTime();
        CoreAssembly a = connected(now) && sl.isLoaded(link.core()) ? CoreAssembly.of(sl, link.core()) : null;
        boolean fed = false;
        if (a != null && a.linked()) {
            fed = mode().feeds() && feed(a, now);
            if (!fed) {
                recharge(a, now);
            }
        }
        if (fed != feeding) {
            feeding = fed;
            sync(true);
        } else if (now % 10 == 0) {
            sync(false);
        }
    }

    private boolean feed(CoreAssembly a, long now) {
        double ratio = BulwarkConfig.get(BulwarkConfig.EMERGENCY_FE_PER_PULSE);
        if (!a.energyRule() || !a.state().projecting() || ratio <= 0) {
            return false;
        }
        double floor = a.feCapacity() * 0.05;
        if (a.feStored() >= floor) {
            return false;
        }
        int slot = feedSlot >= 0 && cells[feedSlot] > 0 ? feedSlot : fullSlot();
        if (slot < 0) {
            return false;
        }
        int fe = (int) EmergencyRules.feed(cells[slot], ratio, a.feStored(), floor, Integer.MAX_VALUE);
        int got = fe <= 0 ? 0 : a.acceptFe(fe, false, false, now);
        if (got <= 0) {
            return false;
        }
        feedSlot = slot;
        cells[slot] = Math.max(0, cells[slot] - got / ratio);
        if (cells[slot] < 1) {
            discharge(slot, now);
            feedSlot = -1;
        }
        setChanged();
        return true;
    }

    private void recharge(CoreAssembly a, long now) {
        if (!a.state().projecting() || a.fcStored() < a.fcCapacity() * 0.8 || a.ticksSinceHit(now) < 200) {
            return;
        }
        for (int i = 0; i < SLOTS; i++) {
            if (has(i) && !full(i)) {
                feedSlot = feedSlot == i ? -1 : feedSlot;
                double rate = BulwarkConfig.get(BulwarkConfig.EMERGENCY_RECHARGE_RATE);
                double gain = Math.min(rate / BulwarkConfig.get(BulwarkConfig.EMERGENCY_RECHARGE_COST), capacity() - cells[i]);
                if (gain > 0 && a.payAura(gain * BulwarkConfig.get(BulwarkConfig.EMERGENCY_RECHARGE_COST), now)) {
                    cells[i] += gain;
                    setChanged();
                    if (full(i)) {
                        cells[i] = capacity();
                        changed();
                        play(BulwarkSounds.EMERGENCY_CELL_CHARGED.get(), 0.7f, 1.0f);
                    }
                }
                return;
            }
        }
    }

    private void play(SoundEvent s, float volume, float pitch) {
        if (level != null) {
            level.playSound(null, worldPosition, s, SoundSource.BLOCKS, volume, pitch);
        }
    }

    private void sync(boolean always) {
        int h = remote ? 1 : 0;
        for (double c : cells) {
            h = h * 31 + (c < 0 ? -1 : (int) Math.ceil(c / capacity() * STEPS));
        }
        if (always || h != sent) {
            sent = h;
            if (level != null && !level.isClientSide) {
                sendData();
            }
        }
    }

    @Override
    public ModuleType bulwark$type() {
        return ModuleType.EMERGENCY_RACK;
    }

    @Override
    public ModuleLink bulwark$link() {
        return link;
    }

    boolean connected(long now) {
        return link.live(now);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ModuleLinks.loaded(this);
        if (level instanceof ServerLevel sl) {
            EmergencyRacks.add(sl, this);
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level instanceof ServerLevel sl) {
            EmergencyRacks.remove(sl, this);
        }
    }

    @Override
    public void clearContent() {
        Arrays.fill(cells, NONE);
        feedSlot = -1;
    }

    @Override
    public void destroy() {
        super.destroy();
        for (int i = 0; i < SLOTS; i++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), item(i));
            cells[i] = NONE;
        }
    }

    private final IItemHandler items = new IItemHandler() {
        @Override
        public int getSlots() {
            return SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return item(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (isRemoved() || !isItemValid(slot, stack) || has(slot)) {
                return stack;
            }
            if (!simulate) {
                put(slot, stack);
            }
            return stack.copyWithCount(stack.getCount() - 1);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (isRemoved() || amount < 1 || !full(slot)) {
                return ItemStack.EMPTY;
            }
            return simulate ? item(slot) : take(slot);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isCell(stack);
        }
    };

    public IItemHandler items() {
        return items;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        for (int i = 0; i < SLOTS; i++) {
            if (has(i)) {
                tag.putDouble("Cell" + i, cells[i]);
            }
        }
        tag.putBoolean("Remote", remote);
        link.writeLong(tag, "Core");
        if (clientPacket) {
            tag.putBoolean("Feeding", feeding);
            tag.putInt("Fired", fireCount);
            tag.putInt("FiredSlot", firedSlot);
        } else if (feedSlot >= 0) {
            tag.putInt("FeedSlot", feedSlot);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (mode != null && (mode.value < 0 || mode.value >= Mode.values().length)) {
            mode.value = 0;
        }
        for (int i = 0; i < SLOTS; i++) {
            double c = tag.contains("Cell" + i) ? tag.getDouble("Cell" + i) : NONE;
            cells[i] = c < 0 ? NONE : Double.isFinite(c) ? Math.min(c, capacity()) : 0;
        }
        remote = tag.getBoolean("Remote");
        link.read(tag, "Core");
        if (clientPacket) {
            feeding = tag.getBoolean("Feeding");
            int n = tag.getInt("Fired"), slot = tag.getInt("FiredSlot");
            if (n > fireCount && slot >= 0 && slot < SLOTS && level != null) {
                firedAt[slot] = level.getGameTime();
            }
            fireCount = n;
        } else {
            feedSlot = tag.contains("FeedSlot") ? Math.max(-1, Math.min(SLOTS - 1, tag.getInt("FeedSlot"))) : -1;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        line(tooltip, Component.translatable("block.create_bulwark.emergency_rack"), ChatFormatting.WHITE);
        int full = 0, held = 0;
        float charging = -1;
        for (int i = 0; i < SLOTS; i++) {
            held += has(i) ? 1 : 0;
            full += full(i) ? 1 : 0;
            if (has(i) && !full(i) && charging < 0) {
                charging = fill(i);
            }
        }
        line(tooltip, Component.translatable("create_bulwark.emergency_rack.goggles_cells", full, held), full > 0 ? ChatFormatting.GREEN : ChatFormatting.RED);
        if (charging >= 0) {
            line(tooltip, Component.translatable("create_bulwark.emergency_rack." + (feeding ? "goggles_in_use" : "goggles_charging"), Math.round(charging * 100)), ChatFormatting.GOLD);
        }
        line(tooltip, Component.translatable("create_bulwark.emergency_rack.goggles_mode", Component.translatable(mode().getTranslationKey())), ChatFormatting.GRAY);
        line(tooltip, Component.translatable("create_bulwark.emergency_rack." + (remote ? "linked" : "local")), remote ? ChatFormatting.AQUA : ChatFormatting.GRAY);
        com.en001.bulwark.network.CoreStatusPayload p = bulwark$field() == null ? null : com.en001.bulwark.client.ClientCoreCache.get(bulwark$field());
        if (p == null || !p.bulwark()) {
            line(tooltip, Component.translatable("create_bulwark.energy_port.goggles_unlinked"), ChatFormatting.RED);
        } else if (feeding) {
            line(tooltip, Component.translatable("create_bulwark.emergency_rack.goggles_feeding"), ChatFormatting.YELLOW);
        }
        return true;
    }

    private static void line(List<Component> tooltip, MutableComponent c, ChatFormatting colour) {
        tooltip.add(Component.literal("    ").append(c.withStyle(colour)));
    }
}
