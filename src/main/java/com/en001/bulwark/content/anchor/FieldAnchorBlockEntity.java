package com.en001.bulwark.content.anchor;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.client.GoggleText;
import com.en001.bulwark.content.energy.EmergencyCellItem;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.CoreRegistry;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.FieldConfig;
import com.en001.bulwark.core.FieldMetrics;
import com.en001.bulwark.core.GeneratorClass;
import com.en001.bulwark.core.HeatBand;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.registry.AnchorRegistry;
import com.en001.bulwark.registry.BulwarkRegistry;
import com.en001.bulwark.registry.BulwarkSounds;
import com.en001.bulwark.util.WorldPos;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class FieldAnchorBlockEntity extends BulwarkGeneratorBlockEntity {
    public static final int CELL_SLOT = 0, SPENT_SLOT = 1;
    private static final int SECOND = 20;

    private AnchorLink link;
    private long placedAt = -1;
    private double openCell;

    private final ItemStackHandler cells = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == CELL_SLOT ? isCell(stack) : stack.is(BulwarkRegistry.SPENT_EMERGENCY_CELL.get());
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final IItemHandler cellAccess = new CellAccess();

    public record Shown(LinkState line, int distance, int fePerTick, int cells, int spent, int openCellFe, boolean dry, boolean tooLarge) {
        static final Shown EMPTY = new Shown(LinkState.NONE, 0, 0, 0, 0, 0, false, false);
    }

    private Shown shown = Shown.EMPTY;
    private BulwarkGeneratorBlockEntity generator;
    private long nextSearch = Long.MIN_VALUE;
    private double distance;
    private boolean fedThisSecond, dry, tooLarge;
    private int unsettledSeconds;
    private LinkState reason = LinkState.NONE;
    private long deliveredThisSecond;

    public FieldAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(AnchorRegistry.FIELD_ANCHOR_BE.get(), pos, state);
    }

    public static boolean isCell(ItemStack stack) {
        return stack.getItem() instanceof EmergencyCellItem;
    }

    public AnchorLink link() {
        return link;
    }

    public Shown shown() {
        return shown;
    }

    public ItemStackHandler cells() {
        return cells;
    }

    @Override
    public IItemHandler fuelAccess() {
        return cellAccess;
    }

    @Override
    protected boolean switchedOn(int signal) {
        return signal == 0;
    }

    @Override
    protected boolean mayProject(ServerLevel level, ServerSubLevel ship) {
        if (ship != null) {
            var size = bulwark$assembly().shape().measure();
            tooLarge = size == null || !AnchorRules.fitsVehicle(size.maxX - size.minX, size.maxY - size.minY, size.maxZ - size.minZ);
            if (tooLarge) {
                return false;
            }
        } else {
            tooLarge = false;
        }
        CoreAssembly a = bulwark$assembly();
        boolean runs = !a.energyRule() || AnchorRules.mayRun(bulwark$isActive(), a.feStored(), a.fullDrawPerTick());
        dry = !runs;
        return runs;
    }

    @Override
    protected void refuel(ServerLevel level, long now) {
        if (placedAt < 0) {
            placedAt = now;
            setChanged();
        }
        LinkState line = draw(level, now);
        if (line == LinkState.SUPPLIED) {
            fedThisSecond = true;
        } else {
            reason = line;
        }
        if (bulwark$assembly().energyRule()) {
            useCells(level, now, line == LinkState.SUPPLIED || shown.line() == LinkState.SUPPLIED);
        }
        if (now % SECOND == 0) {
            everySecond(level, now);
        }
    }

    private LinkState draw(ServerLevel level, long now) {
        distance = 0;
        if (link == null) {
            return LinkState.NONE;
        }
        boolean here = link.dimension().equals(level.dimension());
        BulwarkGeneratorBlockEntity from = here ? generator(level, now) : null;
        int range = BulwarkConfig.get(AnchorConfig.RANGE);
        if (from != null) {
            distance = WorldPos.of(level, Vec3.atCenterOf(from.getBlockPos())).distanceTo(WorldPos.of(level, Vec3.atCenterOf(worldPosition)));
        }
        LinkState line = AnchorRules.check(true, here, here && level.getChunkSource().getChunkNow(link.pos().getX() >> 4, link.pos().getZ() >> 4) != null,
                from != null, from != null && from.ticking(now), from != null && mayDraw(from), distance, range,
                from != null && from.bulwark$isActive());
        if (line != LinkState.SUPPLIED) {
            return line;
        }
        if (!from.anchorSeats().request(worldPosition, placedAt, now,
                AnchorRules.seats(from.bulwark$generatorClass(), BulwarkConfig.get(AnchorConfig.SEATS)))) {
            return LinkState.NO_SEAT;
        }
        double efficiency = AnchorRules.efficiency(distance, range, BulwarkConfig.get(AnchorConfig.LOSS_AT_RANGE));
        CoreAssembly mine = bulwark$assembly(), theirs = from.bulwark$assembly();
        double pulse = AnchorRules.pulse(mine.fcCapacity() - mine.fcStored(), theirs.band().ordinal() >= HeatBand.HOT.ordinal());
        if (pulse >= 1 && theirs.payAura(pulse / efficiency, now)) {
            mine.injectPulse(pulse);
        }
        if (!mine.energyRule()) {
            return LinkState.SUPPLIED;
        }
        int accepts = mine.acceptFe(GeneratorClass.ANCHOR.bodyFeInput(), true, false, now);
        if (accepts <= 0) {
            return LinkState.SUPPLIED;
        }
        AnchorRules.Transfer t = AnchorRules.transfer(accepts, theirs.anchorSurplus(BulwarkConfig.get(AnchorConfig.PARENT_KEEPS), now), efficiency);
        if (t.delivered() <= 0) {
            return LinkState.NO_SURPLUS;
        }
        double paid = theirs.payAnchor(t.drawn(), now);
        deliveredThisSecond += mine.acceptFe(Math.min(t.delivered(), (int) Math.floor(paid * efficiency + 1.0e-6)), false, false, now);
        from.anchorSeats().drew(paid);
        return LinkState.SUPPLIED;
    }

    private boolean mayDraw(BlockEntity from) {
        return AnchorRules.mayDraw(PassageStore.owner(from), PassageStore.owner(this), PassageStore.trusted(from));
    }

    private BulwarkGeneratorBlockEntity generator(ServerLevel level, long now) {
        UUID id = link.id().orElse(null);
        if (generator != null && FieldAccessService.loaded(level, generator.getBlockPos()) == generator && generator.getBlockPos().equals(link.pos())) {
            return generator;
        }
        generator = null;
        BulwarkGeneratorBlockEntity at = feeder(FieldAccessService.loaded(level, link.pos()));
        if (at != null && (id == null || id.equals(at.linkId()))) {
            return generator = at;
        }
        if (now < nextSearch && nextSearch - now <= SECOND) {
            return null;
        }
        nextSearch = now + SECOND;
        if (id != null) {
            for (BlockEntity be : CoreRegistry.in(level)) {
                BulwarkGeneratorBlockEntity other = feeder(be);
                if (other != null && id.equals(other.linkId())) {
                    return follow(level, other);
                }
            }
        }
        return at != null && mayDraw(at) ? follow(level, at) : null;
    }

    private BulwarkGeneratorBlockEntity follow(ServerLevel level, BulwarkGeneratorBlockEntity to) {
        link = AnchorLink.to(level, to);
        setChanged();
        return generator = to;
    }

    static BulwarkGeneratorBlockEntity feeder(BlockEntity be) {
        return be instanceof BulwarkGeneratorBlockEntity g && !(g instanceof FieldAnchorBlockEntity) ? g : null;
    }

    private void useCells(ServerLevel level, long now, boolean supplied) {
        CoreAssembly a = bulwark$assembly();
        double price = BulwarkConfig.get(BulwarkConfig.EMERGENCY_FE_PER_PULSE);
        if (price > 0 && AnchorRules.opensCell(supplied, openCell, a.feStored(), a.feCapacity()) && isCell(cells.getStackInSlot(CELL_SLOT))
                && takeCell(level)) {
            double cell = BulwarkConfig.get(BulwarkConfig.EMERGENCY_CELL_FC);
            openCell = AnchorRules.cellFe(cell, a.injectPulse(cell), price);
            FieldMetrics.inc("anchor:cell");
            sound(level, BulwarkSounds.EMERGENCY_DISCHARGE.get(), 1.0f, 1.0f);
        }
        if (openCell >= 1) {
            openCell -= a.acceptFe((int) Math.min(openCell, 1.0e9), false, false, now);
            setChanged();
        } else if (openCell > 0) {
            openCell = 0;
        }
    }

    private boolean takeCell(ServerLevel level) {
        if (cells.extractItem(CELL_SLOT, 1, false).isEmpty()) {
            return false;
        }
        ItemStack left = cells.insertItem(SPENT_SLOT, new ItemStack(BulwarkRegistry.SPENT_EMERGENCY_CELL.get()), false);
        if (!left.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), left);
        }
        return true;
    }

    public ItemStack takeOut() {
        int slot = cells.getStackInSlot(SPENT_SLOT).isEmpty() ? CELL_SLOT : SPENT_SLOT;
        return cells.extractItem(slot, 64, false);
    }

    void spill() {
        for (int i = 0; i < cells.getSlots(); i++) {
            ItemStack s = cells.getStackInSlot(i);
            if (!s.isEmpty() && level != null) {
                Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), s.copy());
                cells.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    private void everySecond(ServerLevel level, long now) {
        LinkState line = settle(fedThisSecond ? LinkState.SUPPLIED : reason);
        CoreAssembly a = bulwark$assembly();
        if (generator != null && (line == LinkState.SUPPLIED || line == LinkState.NO_SURPLUS)) {
            takeSettings(generator);
        }
        LinkState before = shown.line();
        boolean first = shown == Shown.EMPTY;
        Shown next = new Shown(line, (int) Math.round(distance), (int) Math.round(deliveredThisSecond / (double) SECOND),
                cells.getStackInSlot(CELL_SLOT).getCount(), cells.getStackInSlot(SPENT_SLOT).getCount(), (int) openCell, dry, tooLarge);
        deliveredThisSecond = 0;
        fedThisSecond = false;
        if (line != before) {
            lineChanged(level, line, before, first);
        }
        double left = AnchorRules.endurance(a.feStored(), openCell, a.fullDrawPerTick());
        if (line != LinkState.SUPPLIED && next.cells() == 0 && bulwark$isActive() && a.energyRule() && left < AnchorRules.LOW_SECONDS
                && left >= BulwarkConfig.get(BulwarkConfig.ENERGY_ALERT_SECONDS) + 10 && now % (10 * SECOND) == 0) {
            sound(level, BulwarkSounds.FIELD_LOW_ENERGY.get(), 1.0f, 1.0f);
        }
        if (!next.equals(shown)) {
            shown = next;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private LinkState settle(LinkState now) {
        LinkState before = shown.line();
        int needs = AnchorRules.settleSeconds(before, now);
        unsettledSeconds = needs > 0 ? unsettledSeconds + 1 : 0;
        return unsettledSeconds < needs ? before : now;
    }

    private void lineChanged(ServerLevel level, LinkState line, LinkState before, boolean first) {
        if (line == LinkState.SUPPLIED) {
            FieldMetrics.inc("anchor:linked");
            sound(level, BulwarkSounds.MACHINE_LINK_FOUND.get(), 1.0f, 1.0f);
            tell(level, Component.translatable("create_bulwark.anchor.tell.supplied", where(), (int) Math.round(distance),
                    lossPercent(distance)).withStyle(ChatFormatting.AQUA));
        } else if (line != LinkState.NONE && (first || before == LinkState.SUPPLIED)) {
            FieldMetrics.inc("anchor:lost:" + line.name().toLowerCase(java.util.Locale.ROOT));
            sound(level, BulwarkSounds.MACHINE_LINK_LOST.get(), 1.0f, 1.0f);
            CoreAssembly a = bulwark$assembly();
            int seconds = (int) Math.min(359_999, AnchorRules.endurance(a.feStored(), openCell, a.fullDrawPerTick()));
            tell(level, Component.translatable("create_bulwark.anchor.tell.lost", where(), Component.translatable(line.key()), clock(seconds))
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    public static int lossPercent(double distance) {
        return (int) Math.round(100.0 * (1.0 - AnchorRules.efficiency(distance, BulwarkConfig.get(AnchorConfig.RANGE),
                BulwarkConfig.get(AnchorConfig.LOSS_AT_RANGE))));
    }

    public static String clock(int seconds) {
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    private String where() {
        return worldPosition.toShortString();
    }

    private void sound(ServerLevel level, SoundEvent s, float volume, float pitch) {
        Vec3 at = WorldPos.of(level, Vec3.atCenterOf(worldPosition));
        level.playSound(null, at.x, at.y, at.z, s, SoundSource.BLOCKS, volume, pitch);
    }

    private void tell(ServerLevel level, Component message) {
        Vec3 at = WorldPos.of(level, Vec3.atCenterOf(worldPosition));
        UUID owner = PassageStore.owner(this);
        for (ServerPlayer p : level.players()) {
            double d2 = WorldPos.of(level, p.position()).distanceToSqr(at);
            if (p.getUUID().equals(owner) && d2 <= 128 * 128 || d2 <= 16 * 16 && PassageStore.trusted(this).contains(p.getUUID())) {
                p.displayClientMessage(message, true);
            }
        }
    }

    private void takeSettings(BulwarkGeneratorBlockEntity from) {
        CoreAssembly mine = bulwark$assembly(), theirs = from.bulwark$assembly();
        FieldConfig look = theirs.config();
        mine.linkFrequency(theirs.frequencyKey());
        mine.setProtocol(theirs.protocolNow());
        mine.writeStyleId(look.styleId());
        mine.writeLook(look.styleColor(), look.styleOpacity(), look.styleSpeed(), look.styleScale());
        if (!Objects.equals(PassageStore.get(from), PassageStore.get(this))) {
            PassageStore.set(this, PassageStore.get(from));
        }
        if (!ItemStack.matches(PassageStore.filter(from), PassageStore.filter(this))) {
            PassageStore.setFilter(this, PassageStore.filter(from));
        }
        if (Objects.equals(PassageStore.owner(from), PassageStore.owner(this)) && !PassageStore.trusted(from).equals(PassageStore.trusted(this))) {
            PassageStore.setTrusted(this, PassageStore.trusted(from));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput in) {
        super.applyImplicitComponents(in);
        link = in.get(AnchorRegistry.LINK.get());
        Float radius = in.get(AnchorRegistry.RADIUS.get());
        if (radius != null) {
            bulwark$assembly().setClassRadius(radius);
        }
        Double charge = in.get(AnchorRegistry.CHARGE.get());
        if (charge != null) {
            bulwark$assembly().restoreFe(charge);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder out) {
        super.collectImplicitComponents(out);
        if (link != null) {
            out.set(AnchorRegistry.LINK.get(), link);
        }
        double radius = bulwark$assembly().classRadius();
        if (radius != GeneratorClass.ANCHOR.defaultRadius()) {
            out.set(AnchorRegistry.RADIUS.get(), (float) radius);
        }
        double charge = Math.floor(bulwark$assembly().feStored() + openCell);
        if (charge >= 1) {
            out.set(AnchorRegistry.CHARGE.get(), charge);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeAnchor(tag);
        tag.putLong("PlacedAt", placedAt);
        tag.putDouble("OpenCell", openCell);
        tag.put("Cells", cells.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        link = AnchorLink.CODEC.parse(NbtOps.INSTANCE, tag.get("Link")).result().orElse(null);
        generator = null;
        int[] s = tag.getIntArray("Shown");
        shown = s.length < 8 ? Shown.EMPTY : new Shown(LinkState.byId(s[0]), s[1], s[2], s[3], s[4], s[5], s[6] != 0, s[7] != 0);
        if (tag.contains("Cells")) {
            placedAt = tag.contains("PlacedAt") ? tag.getLong("PlacedAt") : -1;
            double open = tag.getDouble("OpenCell");
            openCell = open > 0 && Double.isFinite(open) ? open : 0;
            cells.deserializeNBT(registries, tag.getCompound("Cells"));
            if (cells.getSlots() != 2) {
                cells.setSize(2);
            }
        }
    }

    private void writeAnchor(CompoundTag tag) {
        if (link != null) {
            AnchorLink.CODEC.encodeStart(NbtOps.INSTANCE, link).result().ifPresent(t -> tag.put("Link", t));
        }
        tag.putIntArray("Shown", new int[]{shown.line().ordinal(), shown.distance(), shown.fePerTick(), shown.cells(), shown.spent(),
                shown.openCellFe(), shown.dry() ? 1 : 0, shown.tooLarge() ? 1 : 0});
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        writeAnchor(tag);
        return tag;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        GoggleText.anchor(this, tooltip);
        return true;
    }

    private final class CellAccess implements IItemHandler {
        private boolean live() {
            return level instanceof ServerLevel server && FieldAccessService.loaded(server, worldPosition) == FieldAnchorBlockEntity.this;
        }

        @Override
        public int getSlots() {
            return cells.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return cells.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return live() && slot == CELL_SLOT ? cells.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return live() && slot == SPENT_SLOT ? cells.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return cells.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return cells.isItemValid(slot, stack);
        }
    }

    public static boolean mayUse(ServerLevel level, BlockPos pos, Player player) {
        return player instanceof ServerPlayer p && FieldAccessService.mayEdit(level, pos, p);
    }
}
