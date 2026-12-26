package com.en001.bulwark.content.energy;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.ModuleLink;
import com.en001.bulwark.content.module.ModuleLinks;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.core.FieldEnergy;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.List;
import java.util.Locale;

public class FieldEnergyPortBlockEntity extends SmartBlockEntity implements BulwarkModule, IHaveGoggleInformation {
    public static final int[] RATES = {0, 1000, 2000, 5000, 10000, 20000, 50000, 100000, 200000, 500000, 1000000, 2000000, 5000000,
            10000000, 20000000, 50000000, 100000000};
    private static final int DEFAULT_STEP = 7;

    private ScrollValueBehaviour rate;
    private final ModuleLink link = new ModuleLink();
    private long inTick = Long.MIN_VALUE;
    private int inThisTick;
    private int lastSecond;
    private int secondSum;

    public FieldEnergyPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        rate = new ScrollValueBehaviour(Component.translatable("create_bulwark.energy_port.rate"), this,
                new CenteredSideValueBoxTransform((state, dir) -> dir.getAxis().isHorizontal()));
        rate.between(0, RATES.length - 1);
        rate.withFormatter(i -> format(ratePerTick(i)));
        rate.setValue(DEFAULT_STEP);
        behaviours.add(rate);
    }

    public static int ratePerTick(int step) {
        int s = Math.max(0, Math.min(RATES.length - 1, step));
        return Math.min(RATES[s], BulwarkConfig.get(BulwarkConfig.ENERGY_PORT_MAX_RATE));
    }

    public int ratePerTick() {
        return ratePerTick(rate == null ? DEFAULT_STEP : rate.getValue());
    }

    public int fePerSecond() {
        return lastSecond;
    }

    static String format(int fe) {
        if (fe >= 1000000) {
            return String.format(Locale.ROOT, "%sM", trim(fe / 1000000.0));
        }
        if (fe >= 1000) {
            return String.format(Locale.ROOT, "%sk", trim(fe / 1000.0));
        }
        return Integer.toString(fe);
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : String.format(Locale.ROOT, "%.1f", v);
    }

    public IEnergyStorage energy() {
        if (!(level instanceof ServerLevel sl)) {
            return null;
        }
        return FieldEnergy.storage(sl::getGameTime, () -> {
            if (isRemoved() || level != sl || !sl.isLoaded(worldPosition) || sl.getBlockEntity(worldPosition) != this
                    || !link.live(sl.getGameTime())) {
                return null;
            }
            var field = FieldEnergy.field(sl, link.core());
            return field != null && field.ownsPortClaim(link.claimedAt()) ? field : null;
        }, new FieldEnergy.Rate() {
            @Override
            public int left(long gameTime) {
                roll(gameTime);
                return Math.max(0, ratePerTick() - inThisTick);
            }

            @Override
            public void took(int amount, long gameTime) {
                roll(gameTime);
                inThisTick += amount;
                secondSum += amount;
            }
        });
    }

    private void roll(long gameTime) {
        if (gameTime != inTick) {
            inTick = gameTime;
            inThisTick = 0;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level instanceof ServerLevel sl && sl.getGameTime() % 20 == 0) {
            int sec = secondSum;
            secondSum = 0;
            if (sec != lastSecond) {
                lastSecond = sec;
                sendData();
            }
        }
    }

    @Override
    public ModuleType bulwark$type() {
        return ModuleType.ENERGY_PORT;
    }

    @Override
    public ModuleLink bulwark$link() {
        return link;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ModuleLinks.loaded(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        link.writeLong(tag, "Core");
        if (clientPacket) {
            tag.putInt("LastSecond", lastSecond);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        link.read(tag, "Core");
        if (clientPacket) {
            lastSecond = tag.getInt("LastSecond");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.create_bulwark.field_energy_port")));
        tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.energy_port.goggles_rate",
                format(ratePerTick()))).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.energy_port.goggles_direction"))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.energy_port.goggles_flow",
                format(lastSecond / 20))).withStyle(ChatFormatting.GRAY));
        com.en001.bulwark.network.CoreStatusPayload p = bulwark$field() == null ? null : com.en001.bulwark.client.ClientCoreCache.get(bulwark$field());
        if (p == null || !p.bulwark()) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.energy_port.goggles_unlinked"))
                    .withStyle(ChatFormatting.RED));
        } else if (p.feCapacity() > 0) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create_bulwark.energy.goggles_store",
                    format((int) p.feStored()), format((int) p.feCapacity()))).withStyle(ChatFormatting.AQUA));
        }
        return true;
    }
}
