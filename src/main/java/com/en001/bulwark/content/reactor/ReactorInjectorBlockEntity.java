package com.en001.bulwark.content.reactor;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.item.ItemHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;

public class ReactorInjectorBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final int FUEL = 0, SPENT_FROM = 1, SLOTS = 3;

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == FUEL && ReactorFuels.grade(stack) != null;
        }

        @Override
        protected void onContentsChanged(int slot) {
            changed = true;
        }
    };
    private final IItemHandler access = new Access();
    private boolean changed;
    private int strokes;

    private int seenStrokes = -1;
    private int strokeAge = STROKE_TICKS;
    static final int STROKE_TICKS = 16;

    public ReactorInjectorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public IItemHandler access() {
        return access;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            strokeAge = Math.min(STROKE_TICKS, strokeAge + 1);
            return;
        }
        if (changed && level.getGameTime() % 4 == 0) {
            changed = false;
            setChanged();
            sendData();
        }
    }

    FuelGrade takeFuel(FuelGrade only) {
        FuelGrade g = ReactorFuels.grade(items.getStackInSlot(FUEL));
        if (g == null || only != null && g != only || isRemoved()) {
            return null;
        }
        items.extractItem(FUEL, 1, false);
        strokes++;
        setChanged();
        if (level != null) {
            AllSoundEvents.MECHANICAL_PRESS_ACTIVATION_ON_BELT.playOnServer(level, worldPosition, 0.35f, 0.7f);
        }
        return g;
    }

    public boolean putSpent(FuelGrade grade) {
        if (isRemoved()) {
            return false;
        }
        ItemStack spent = ReactorFuels.spent(grade);
        for (int i = SPENT_FROM; i < SLOTS; i++) {
            ItemStack there = items.getStackInSlot(i);
            if (there.isEmpty()) {
                items.setStackInSlot(i, spent);
                setChanged();
                return true;
            }
            if (ItemStack.isSameItemSameComponents(there, spent) && there.getCount() < there.getMaxStackSize()) {
                items.setStackInSlot(i, there.copyWithCount(there.getCount() + 1));
                setChanged();
                return true;
            }
        }
        return false;
    }

    int fuelCount() {
        return items.getStackInSlot(FUEL).getCount();
    }

    public ItemStack fuelStack() {
        return items.getStackInSlot(FUEL);
    }

    double fuelShare() {
        ItemStack s = items.getStackInSlot(FUEL);
        return s.isEmpty() ? 0 : (double) s.getCount() / Math.min(items.getSlotLimit(FUEL), s.getMaxStackSize());
    }

    private int spentCount() {
        return items.getStackInSlot(SPENT_FROM).getCount() + items.getStackInSlot(SPENT_FROM + 1).getCount();
    }

    ItemInteractionResult insertByHand(Player player, ItemStack stack) {
        if (level == null || level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        ItemStack rest = items.insertItem(FUEL, stack.copy(), false);
        int used = stack.getCount() - rest.getCount();
        if (used > 0) {
            if (!player.getAbilities().instabuild) {
                stack.shrink(used);
            }
            AllSoundEvents.DEPOT_PLOP.playOnServer(level, worldPosition, 0.6f, 0.9f);
        }
        return ItemInteractionResult.CONSUME;
    }

    InteractionResult takeByHand(Player player) {
        if (level == null || level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!ReactorLookup.mayTouch(level, worldPosition, player)) {
            return InteractionResult.FAIL;
        }
        boolean fuel = player.isShiftKeyDown();
        for (int i = fuel ? FUEL : SPENT_FROM; i < (fuel ? SPENT_FROM : SLOTS); i++) {
            ItemStack s = items.getStackInSlot(i);
            if (!s.isEmpty()) {
                items.setStackInSlot(i, ItemStack.EMPTY);
                player.getInventory().placeItemBackInInventory(s);
                AllSoundEvents.DEPOT_SLIDE.playOnServer(level, worldPosition, 0.6f, 0.9f);
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public void destroy() {
        super.destroy();
        ItemHelper.dropContents(level, worldPosition, items);
    }

    public float ram(float partial) {
        float t = (strokeAge + partial) / STROKE_TICKS;
        if (t >= 1) {
            return 0;
        }
        return t < 0.35f ? t / 0.35f : t < 0.5f ? 1f : 1f - (t - 0.5f) / 0.5f;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Items", items.serializeNBT(registries));
        if (clientPacket) {
            tag.putInt("Strokes", strokes);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        CompoundTag saved = tag.getCompound("Items");
        saved.putInt("Size", SLOTS);
        items.deserializeNBT(registries, saved);
        if (clientPacket) {
            int now = tag.getInt("Strokes");
            if (seenStrokes >= 0 && now != seenStrokes) {
                strokeAge = 0;
            }
            seenStrokes = now;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.create_bulwark.reactor_fuel_injector")));
        ItemStack fuel = items.getStackInSlot(FUEL);
        tooltip.add(Component.literal("    ").append(fuel.isEmpty() ? Component.translatable("create_bulwark.reactor.injector.empty")
                : Component.translatable("create_bulwark.reactor.injector.fuel", fuel.getHoverName(), fuel.getCount())).withStyle(
                fuel.isEmpty() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        int spent = spentCount();
        if (spent > 0) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.reactor.injector.spent", spent))
                    .withStyle(ChatFormatting.GRAY));
        }
        ReactorCouplingBlockEntity.unmounted(tooltip, level, worldPosition, getBlockState());
        return true;
    }

    private final class Access implements IItemHandler {
        @Override
        public int getSlots() {
            return SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == FUEL && !isRemoved() ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot >= SPENT_FROM && !isRemoved() ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return items.isItemValid(slot, stack);
        }
    }
}
