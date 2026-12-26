package com.en001.bulwark.content.personal;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.core.FieldMetrics;
import com.en001.bulwark.registry.BulwarkRegistry;
import com.en001.bulwark.registry.BulwarkSounds;
import com.en001.bulwark.registry.PersonalRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class PersonalEvents {
    public static final TagKey<DamageType> IGNORES = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "personal_field_ignores"));

    private static final String REST = "create_bulwark:emergency_rest";

    private PersonalEvents() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(PersonalEvents::onDamage);
        bus.addListener(PersonalEvents::onUseCell);
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> restOn(e.getEntity()));
    }

    public static void restOn(Player player) {
        long left = player.getPersistentData().getLong(REST) - player.level().getGameTime();
        if (left > 0 && left <= UnitRules.OPEN_TICKS + UnitRules.REST_TICKS) {
            player.getCooldowns().addCooldown(PersonalRegistry.UNIT.get(), (int) left);
        }
    }

    private static void onDamage(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof Player player) || !(player.level() instanceof ServerLevel level)
                || !(player.getOffhandItem().getItem() instanceof PersonalFieldUnitItem unit) || e.getSource().is(IGNORES)
                || !BulwarkConfig.get(PersonalConfig.ENABLED)) {
            return;
        }
        ItemStack stack = player.getOffhandItem();
        UnitState before = PersonalFieldUnitItem.state(stack);
        long now = level.getGameTime();
        if (before.protocol() == UnitProtocol.EMERGENCY && !UnitRules.open(before, now) && player.getCooldowns().isOnCooldown(unit)) {
            return;
        }
        UnitRules.Outcome o = UnitRules.hit(before, e.getNewDamage(), player.getHealth() + player.getAbsorptionAmount(), now,
                BulwarkConfig.get(PersonalConfig.PULSE_PER_POINT));
        if (!(o.absorbed() > 0)) {
            return;
        }
        PersonalFieldUnitItem.set(stack, o.after());
        e.setNewDamage((float) Math.max(0.0, e.getNewDamage() - o.absorbed()));
        FieldMetrics.inc("personal:hit");
        boolean empty = o.after().charge() < 1;
        if (o.opened()) {
            player.getCooldowns().addCooldown(unit, UnitRules.OPEN_TICKS + UnitRules.REST_TICKS);
            player.getPersistentData().putLong(REST, now + UnitRules.OPEN_TICKS + UnitRules.REST_TICKS);
            player.displayClientMessage(Component.translatable("create_bulwark.personal.opened").withStyle(ChatFormatting.GOLD), true);
            level.playSound(null, player.blockPosition(), BulwarkSounds.EMERGENCY_DISCHARGE.get(), SoundSource.PLAYERS, 0.8f, 1.3f);
        } else {
            level.playSound(null, player.blockPosition(), BulwarkSounds.FIELD_IMPACT_LIGHT.get(), SoundSource.PLAYERS, 0.7f, 1.3f);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY(0.7), player.getZ(),
                Math.clamp((int) (o.absorbed() * 2), 4, 24), 0.45, 0.6, 0.45, 0.05);
        if (empty) {
            level.playSound(null, player.blockPosition(), BulwarkSounds.FIELD_DEACTIVATE.get(), SoundSource.PLAYERS, 0.7f, 1.5f);
            player.displayClientMessage(Component.translatable("create_bulwark.personal.empty").withStyle(ChatFormatting.RED), true);
        }
    }

    private static void onUseCell(PlayerInteractEvent.RightClickItem e) {
        Player player = e.getEntity();
        ItemStack cell = e.getItemStack();
        if (e.getHand() != InteractionHand.MAIN_HAND || !BulwarkRegistry.EMERGENCY_CELL.isIn(cell)
                || !player.getOffhandItem().is(PersonalRegistry.UNIT.get())) {
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (player.level() instanceof ServerLevel level && PersonalFieldUnitItem.refill(level, player, player.getOffhandItem())
                && !player.getAbilities().instabuild) {
            cell.shrink(1);
            player.getInventory().placeItemBackInInventory(new ItemStack(BulwarkRegistry.SPENT_EMERGENCY_CELL.get()));
        }
    }
}
