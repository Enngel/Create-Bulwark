package com.en001.bulwark.content.energy;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.ModuleLink;
import com.en001.bulwark.content.module.ModuleLinks;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.core.Affiliation;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.MooringRules;
import com.en001.bulwark.util.WorldPos;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.gui.AllIcons;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class MooringCouplerBlockEntity extends SmartBlockEntity implements BulwarkModule, IHaveGoggleInformation {
    private static final int LOOK_EVERY = 10, REST_TICKS = 40;
    private static final double REST_SHIFT = 0.25;
    public static final double MOUTH = 0.4375;

    public enum Mode implements INamedIconOptions {
        AUTO(AllIcons.I_REFRESH), GIVE(AllIcons.I_PRIORITY_LOW), TAKE(AllIcons.I_PRIORITY_HIGH), OFF(AllIcons.I_PAUSE);

        private final AllIcons icon;

        Mode(AllIcons icon) {
            this.icon = icon;
        }

        @Override
        public AllIcons getIcon() {
            return icon;
        }

        @Override
        public String getTranslationKey() {
            return "create_bulwark.mooring.mode." + name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Status {
        NO_FIELD, OFF, ALONE, FOREIGN, MOVING, GIVING, TAKING, RESERVE, FULL, IDLE
    }

    private ScrollOptionBehaviour<Mode> mode;
    private final ModuleLink link = new ModuleLink();

    private BlockPos partner;
    private BlockPos candidate;
    private Vec3 lastGap;
    private int rested;
    private Status status = Status.ALONE;
    private int flow;
    private int sentFlow;
    public float slide;

    public MooringCouplerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        mode = new ScrollOptionBehaviour<>(Mode.class, Component.translatable("create_bulwark.mooring.mode"), this,
                new CenteredSideValueBoxTransform((state, dir) -> dir.getAxis() != state.getValue(MooringCouplerBlock.FACING).getAxis()));
        behaviours.add(mode);
    }

    public Mode mode() {
        return mode == null ? Mode.AUTO : mode.get();
    }

    private MooringRules.Wish wish() {
        return MooringRules.Wish.values()[mode().ordinal()];
    }

    public BlockPos partner() {
        return partner;
    }

    public int flow() {
        return flow;
    }

    public Status status() {
        return status;
    }

    public int comparator() {
        return partner == null ? 0 : flow != 0 ? 15 : 7;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        long now = sl.getGameTime();
        if (Math.floorMod(now + worldPosition.asLong(), LOOK_EVERY) == 0) {
            look(sl, now);
        }
        MooringCouplerBlockEntity other = partner == null ? null : at(sl, partner);
        if (other != null && worldPosition.asLong() < partner.asLong()) {
            pump(sl, other, now);
        }
        if (now % 20 == 0 && Math.abs(flow - sentFlow) > Math.max(20, Math.abs(sentFlow) / 20) || (flow == 0) != (sentFlow == 0)) {
            sentFlow = flow;
            changed();
        }
    }

    private static MooringCouplerBlockEntity at(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof MooringCouplerBlockEntity c && !c.isRemoved() ? c : null;
    }

    private CoreAssembly field(ServerLevel sl, long now) {
        CoreAssembly a = link.live(now) && sl.isLoaded(link.core()) ? CoreAssembly.of(sl, link.core()) : null;
        return a != null && a.linked() && a.energyRule() ? a : null;
    }

    private void look(ServerLevel sl, long now) {
        if (field(sl, now) == null || mode() == Mode.OFF) {
            letGo(sl);
            say(mode() == Mode.OFF ? Status.OFF : Status.NO_FIELD);
            return;
        }
        double reach = BulwarkConfig.get(BulwarkConfig.MOORING_REACH);
        if (partner != null) {
            MooringCouplerBlockEntity p = at(sl, partner);
            if (p != null && worldPosition.equals(p.partner) && p.field(sl, now) != null && p.mode() != Mode.OFF
                    && gap(p).length() <= reach + 1 && gives(sl, p) != null) {
                return;
            }
            letGo(sl);
        }
        MooringCouplerBlockEntity best = null;
        double near = reach;
        boolean foreign = false;
        for (MooringCouplerBlockEntity c : MooringCouplers.others(sl, this)) {
            if (c.partner != null || c.mode() == Mode.OFF) {
                continue;
            }
            Vec3 gap = gap(c);
            double d = gap.length();
            if (d > near || gap.dot(out()) < 0 || gap.dot(c.out()) > 0 || c.field(sl, now) == null || c.link.core().equals(link.core())) {
                continue;
            }
            if (gives(sl, c) == null) {
                foreign = true;
                continue;
            }
            best = c;
            near = d;
        }
        if (best == null) {
            candidate = null;
            rested = 0;
            say(foreign ? Status.FOREIGN : Status.ALONE);
            return;
        }
        Vec3 gap = gap(best);
        boolean still = best.getBlockPos().equals(candidate) && lastGap != null && gap.distanceTo(lastGap) <= REST_SHIFT;
        rested = still ? rested + LOOK_EVERY : 0;
        candidate = best.getBlockPos();
        lastGap = gap;
        if (rested < REST_TICKS) {
            say(Status.MOVING);
            return;
        }
        join(best);
        best.join(this);
        play(com.en001.bulwark.registry.BulwarkSounds.MOORING_JOIN.get(), 1.0f, 1.0f);
    }

    private void join(MooringCouplerBlockEntity other) {
        partner = other.getBlockPos();
        candidate = null;
        rested = 0;
        status = Status.IDLE;
        changed();
    }

    private void letGo(ServerLevel sl) {
        if (partner == null) {
            return;
        }
        MooringCouplerBlockEntity p = at(sl, partner);
        partner = null;
        flow = 0;
        status = Status.ALONE;
        changed();
        play(com.en001.bulwark.registry.BulwarkSounds.MOORING_RELEASE.get(), 1.0f, 1.0f);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                12, 0.3, 0.3, 0.3, 0.1);
        if (p != null && worldPosition.equals(p.partner)) {
            p.letGo(sl);
        }
    }

    private Boolean gives(ServerLevel sl, MooringCouplerBlockEntity o) {
        BlockPos there = o.link.core();
        BlockEntity mine = sl.getBlockEntity(link.core()), theirs = there == null || !sl.isLoaded(there) ? null : sl.getBlockEntity(there);
        if (mine == null || theirs == null) {
            return null;
        }
        return Affiliation.shares(sl, mine, theirs) ? Boolean.TRUE : Affiliation.shares(sl, theirs, mine) ? Boolean.FALSE : null;
    }

    private void pump(ServerLevel sl, MooringCouplerBlockEntity o, long now) {
        CoreAssembly a = field(sl, now), b = o.field(sl, now);
        if (a == null || b == null) {
            rest(o, Status.NO_FIELD, Status.NO_FIELD);
            return;
        }
        int dir = MooringRules.direction(wish(), aboard(), fill(a), o.wish(), o.aboard(), fill(b));
        if (dir == 0) {
            rest(o, Status.IDLE, Status.IDLE);
            return;
        }
        MooringCouplerBlockEntity giver = dir > 0 ? this : o, taker = dir > 0 ? o : this;
        BlockEntity from = sl.getBlockEntity(giver.link.core()), to = sl.getBlockEntity(taker.link.core());
        if (from == null || to == null || !Affiliation.shares(sl, from, to)) {
            giver.rest(taker, Status.FOREIGN, Status.FOREIGN);
            return;
        }
        CoreAssembly g = dir > 0 ? a : b, t = dir > 0 ? b : a;
        double loss = BulwarkConfig.get(BulwarkConfig.MOORING_LOSS), reserve = BulwarkConfig.get(BulwarkConfig.MOORING_RESERVE);
        int room = t.acceptFe(Integer.MAX_VALUE, true, false, now);
        int left = MooringRules.leaves(g.feStored(), g.feCapacity(), reserve, room, BulwarkConfig.get(BulwarkConfig.MOORING_RATE), loss);
        if (left <= 0) {
            boolean full = room < 2;
            giver.rest(taker, full ? Status.FULL : Status.RESERVE, full ? Status.FULL : Status.RESERVE);
            return;
        }
        int paid = (int) Math.floor(g.takeFe(left));
        int got = t.acceptFe(MooringRules.arrives(paid, loss), false, false, now);
        giver.moved(-paid, Status.GIVING);
        taker.moved(got, Status.TAKING);
    }

    private static double fill(CoreAssembly a) {
        return a.feCapacity() > 0 ? a.feStored() / a.feCapacity() : 1;
    }

    private void moved(int fe, Status s) {
        flow = fe;
        say(s);
    }

    private void rest(MooringCouplerBlockEntity other, Status mine, Status theirs) {
        moved(0, mine);
        other.moved(0, theirs);
    }

    private void say(Status s) {
        if (s != status) {
            status = s;
            changed();
        }
    }

    private boolean aboard() {
        return WorldPos.aboard(this);
    }

    public void pose(BlockPos other, int fe) {
        partner = other;
        flow = fe;
        status = other == null ? Status.ALONE : fe < 0 ? Status.GIVING : Status.TAKING;
    }

    public Vec3 mouth() {
        return WorldPos.of(level, Vec3.atCenterOf(worldPosition).add(front().scale(MOUTH)));
    }

    public Vec3 out() {
        Vec3 c = Vec3.atCenterOf(worldPosition);
        return WorldPos.of(level, c.add(front())).subtract(WorldPos.of(level, c));
    }

    private Vec3 front() {
        return Vec3.atLowerCornerOf(getBlockState().getValue(MooringCouplerBlock.FACING).getNormal());
    }

    private Vec3 gap(MooringCouplerBlockEntity other) {
        return other.mouth().subtract(mouth());
    }

    private void play(SoundEvent s, float volume, float pitch) {
        level.playSound(null, worldPosition, s, SoundSource.BLOCKS, volume, pitch);
    }

    private void changed() {
        if (level != null && !level.isClientSide) {
            sendData();
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    @Override
    public ModuleType bulwark$type() {
        return ModuleType.MOORING_COUPLER;
    }

    @Override
    public ModuleLink bulwark$link() {
        return link;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ModuleLinks.loaded(this);
        if (level instanceof ServerLevel sl) {
            MooringCouplers.add(sl, this);
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level instanceof ServerLevel sl) {
            MooringCouplers.remove(sl, this);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        link.writeLong(tag, "Core");
        if (clientPacket) {
            if (partner != null) {
                tag.putLong("Partner", partner.asLong());
            }
            tag.putInt("Flow", flow);
            tag.putByte("Status", (byte) status.ordinal());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (mode != null && (mode.value < 0 || mode.value >= Mode.values().length)) {
            mode.value = 0;
        }
        link.read(tag, "Core");
        if (clientPacket) {
            partner = tag.contains("Partner") ? BlockPos.of(tag.getLong("Partner")) : null;
            flow = tag.getInt("Flow");
            status = Status.values()[Math.max(0, Math.min(Status.values().length - 1, tag.getByte("Status")))];
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        line(tooltip, Component.translatable("block.create_bulwark.mooring_coupler"), ChatFormatting.WHITE);
        ChatFormatting colour = switch (status) {
            case GIVING, TAKING -> ChatFormatting.GREEN;
            case NO_FIELD, FOREIGN -> ChatFormatting.RED;
            case MOVING, RESERVE -> ChatFormatting.GOLD;
            default -> ChatFormatting.GRAY;
        };
        line(tooltip, Component.translatable("create_bulwark.mooring.status." + status.name().toLowerCase(Locale.ROOT),
                String.format(Locale.ROOT, "%,d", Math.abs(flow))), colour);
        line(tooltip, Component.translatable("create_bulwark.mooring.goggles_mode", Component.translatable(mode().getTranslationKey())), ChatFormatting.GRAY);
        return true;
    }

    private static void line(List<Component> tooltip, MutableComponent c, ChatFormatting colour) {
        tooltip.add(Component.literal("    ").append(c.withStyle(colour)));
    }
}
