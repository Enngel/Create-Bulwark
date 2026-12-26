package com.en001.bulwark.content.personal;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.core.Affiliation;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.FieldMetrics;
import com.en001.bulwark.core.HeatBand;
import com.en001.bulwark.field.FieldShell;
import com.en001.bulwark.field.Fields;
import com.en001.bulwark.registry.BulwarkSounds;
import com.en001.bulwark.registry.PersonalRegistry;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class PersonalFieldUnitItem extends Item {
    private static final int STEP = 10;

    public PersonalFieldUnitItem(Properties properties) {
        super(properties);
    }

    public static UnitState state(ItemStack stack) {
        return stack.getOrDefault(PersonalRegistry.STATE.get(), UnitState.EMPTY);
    }

    public static void set(ItemStack stack, UnitState s) {
        stack.set(PersonalRegistry.STATE.get(), s);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(level instanceof ServerLevel server) || !(entity instanceof Player player) || (level.getGameTime() + entity.getId()) % STEP != 0
                || player.getOffhandItem() != stack || !BulwarkConfig.get(PersonalConfig.ENABLED)) {
            return;
        }
        long now = level.getGameTime();
        UnitState s = state(stack);
        int wants = UnitRules.gridWants(s, now, STEP);
        if (wants <= 0) {
            return;
        }
        for (FieldShell shell : Fields.in(server)) {
            if (!shell.contains(player.getBoundingBox().getCenter()) || !(server.getBlockEntity(shell.generator()) instanceof BulwarkCoreHolder h)
                    || !Affiliation.entityOnSide(server, server.getBlockEntity(shell.generator()), player)) {
                continue;
            }
            CoreAssembly core = h.bulwark$assembly();
            int gives = UnitRules.gridGives(wants, core.fcStored(), core.fcCapacity(), core.band().ordinal() >= HeatBand.HOT.ordinal());
            if (gives > 0 && core.payAura(gives, now)) {
                set(stack, s.withCharge(s.charge() + gives));
                if (s.charge() + gives >= UnitRules.GRID_CAPACITY) {
                    server.playSound(null, player.blockPosition(), BulwarkSounds.FIELD_RECHARGE_FULL.get(), SoundSource.PLAYERS, 0.5f, 1.4f);
                }
                return;
            }
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        UnitState s = state(stack);
        int wait = UnitRules.protocolLock(s, level.getGameTime());
        if (wait > 0) {
            player.displayClientMessage(Component.translatable("create_bulwark.personal.locked", (wait + 19) / 20).withStyle(ChatFormatting.GOLD), true);
            return InteractionResultHolder.fail(stack);
        }
        UnitProtocol p = s.protocol().next();
        set(stack, s.withProtocol(p));
        player.displayClientMessage(Component.translatable("create_bulwark.personal.protocol", Component.translatable(p.key()))
                .withStyle(ChatFormatting.AQUA), true);
        level.playSound(null, player.blockPosition(), BulwarkSounds.LENS_CLICK.get(), SoundSource.PLAYERS, 0.8f, 1.2f);
        return InteractionResultHolder.consume(stack);
    }

    static boolean refill(ServerLevel level, Player player, ItemStack unit) {
        if (!BulwarkConfig.get(PersonalConfig.ENABLED)) {
            player.displayClientMessage(Component.translatable("create_bulwark.personal.off").withStyle(ChatFormatting.RED), true);
            return false;
        }
        UnitState s = state(unit);
        if (!UnitRules.takesCell(s)) {
            player.displayClientMessage(Component.translatable("create_bulwark.personal.full").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        set(unit, s.withCharge(UnitRules.CAPACITY));
        FieldMetrics.inc("personal:cell");
        level.playSound(null, player.blockPosition(), BulwarkSounds.EMERGENCY_CELL_IN.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        player.displayClientMessage(Component.translatable("create_bulwark.personal.filled").withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return state(stack).charge() < UnitRules.CAPACITY;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * state(stack).charge() / UnitRules.CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return switch (state(stack).protocol()) {
            case RESERVE -> 0x7FF0FF;
            case GRID -> 0xFFD67A;
            case EMERGENCY -> 0xFF7A5A;
        };
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || before.getItem() != after.getItem();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        UnitState s = state(stack);
        Locale loc = com.en001.bulwark.client.ClientLang.locale();
        tooltip.add(Component.translatable("create_bulwark.personal.charge", String.format(loc, "%,d", s.charge()),
                String.format(loc, "%,d", UnitRules.CAPACITY)).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("create_bulwark.personal.protocol", Component.translatable(s.protocol().key())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(s.protocol().key() + ".desc").withStyle(ChatFormatting.GRAY));
        if (!BulwarkConfig.get(PersonalConfig.ENABLED)) {
            tooltip.add(Component.translatable("create_bulwark.personal.off").withStyle(ChatFormatting.RED));
        }
    }
}
