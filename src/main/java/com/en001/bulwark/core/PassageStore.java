package com.en001.bulwark.core;

import com.en001.bulwark.Bulwark;
import com.mojang.serialization.Codec;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class PassageStore {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Bulwark.MOD_ID);

    private static final Codec<PassageRules> CODEC = Codec.STRING.xmap(
            PassageRules::decode, PassageRules::encode);

    public static final Supplier<AttachmentType<PassageRules>> RULES = ATTACHMENTS.register("passage_rules",
            () -> AttachmentType.builder(PassageStore::baseRules).serialize(CODEC).build());

    public static final Supplier<AttachmentType<String>> OWNER = ATTACHMENTS.register("field_owner",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).build());

    public static final Supplier<AttachmentType<String>> TRUSTED = ATTACHMENTS.register("field_trusted",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).build());

    public static final Supplier<AttachmentType<String>> COMPUTERS = ATTACHMENTS.register("field_computers",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).build());

    public static final Supplier<AttachmentType<net.minecraft.world.item.ItemStack>> FILTER = ATTACHMENTS.register("item_filter",
            () -> AttachmentType.builder(() -> net.minecraft.world.item.ItemStack.EMPTY)
                    .serialize(net.minecraft.world.item.ItemStack.OPTIONAL_CODEC).build());

    private PassageStore() {
    }

    public static net.minecraft.world.item.ItemStack filter(BlockEntity core) {
        try {
            return core != null && core.hasData(FILTER) ? core.getData(FILTER) : net.minecraft.world.item.ItemStack.EMPTY;
        } catch (Throwable t) {
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
    }

    public static void setFilter(BlockEntity core, net.minecraft.world.item.ItemStack stack) {
        if (core == null) {
            return;
        }
        if (stack == null || stack.isEmpty()) {
            if (core.hasData(FILTER)) {
                core.removeData(FILTER);
            }
        } else {
            core.setData(FILTER, stack.copyWithCount(1));
        }
        core.setChanged();
        com.en001.bulwark.field.PassageHooks.invalidate();
    }

    public static java.util.UUID owner(BlockEntity core) {
        try {
            if (core == null || !core.hasData(OWNER)) {
                return null;
            }
            String s = core.getData(OWNER);
            return s.isEmpty() ? null : java.util.UUID.fromString(s);
        } catch (Throwable t) {
            return null;
        }
    }

    public static java.util.Set<java.util.UUID> trusted(BlockEntity core) {
        try {
            if (core == null || !core.hasData(TRUSTED)) {
                return java.util.Set.of();
            }
            return java.util.Collections.unmodifiableSet(FieldAccess.decode(core.getData(TRUSTED)));
        } catch (Throwable t) {
            return java.util.Set.of();
        }
    }

    public static void setTrusted(BlockEntity core, java.util.Set<java.util.UUID> players) {
        if (core == null) {
            return;
        }
        if (players == null || players.isEmpty()) {
            if (core.hasData(TRUSTED)) {
                core.removeData(TRUSTED);
            }
        } else {
            core.setData(TRUSTED, FieldAccess.encode(players));
        }
        core.setChanged();
    }

    public static void setOwner(BlockEntity core, java.util.UUID who) {
        if (core == null || who == null || who.equals(owner(core))) {
            return;
        }
        setTrusted(core, java.util.Set.of());
        com.en001.bulwark.core.io.ComputerAccess.clear(core);
        core.setData(OWNER, who.toString());
        core.setChanged();
        com.en001.bulwark.field.PassageHooks.invalidate();
    }

    public static void claimOwner(BlockEntity core, java.util.UUID who) {
        if (core == null || who == null || owner(core) != null) {
            return;
        }
        core.setData(OWNER, who.toString());
        core.setChanged();
        com.en001.bulwark.field.PassageHooks.invalidate();
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    public static PassageRules get(BlockEntity core) {
        try {
            return core != null && core.hasData(RULES) ? core.getData(RULES) : null;
        } catch (Throwable t) {
            return null;
        }
    }

    public static void set(BlockEntity core, PassageRules rules) {
        if (core == null) {
            return;
        }
        if (rules == null || rules.isBase()) {
            if (core.hasData(RULES)) {
                core.removeData(RULES);
            }
        } else {
            core.setData(RULES, rules.copy());
        }
        core.setChanged();
        com.en001.bulwark.field.PassageHooks.invalidate();
    }

    public static PassageRules baseRules() {
        return PassageRules.base();
    }
}
