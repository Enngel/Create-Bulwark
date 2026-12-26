package com.en001.bulwark.content.module;

import com.en001.bulwark.client.GoggleText;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.core.io.LinkAccess;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public abstract class SmartModuleBlockEntity extends SmartBlockEntity implements BulwarkModule, IHaveGoggleInformation {
    private static final int ACCESS_TICKS = 20;
    private final ModuleType type;
    private final ModuleLink link = new ModuleLink();
    private String author = LinkAccess.NOBODY;
    private boolean denied;
    private long accessTick = Long.MIN_VALUE / 2;

    protected SmartModuleBlockEntity(ModuleType type, BlockEntityType<?> be, BlockPos pos, BlockState state) {
        super(be, pos, state);
        this.type = type;
    }

    @Override
    public ModuleType bulwark$type() {
        return type;
    }

    @Override
    public ModuleLink bulwark$link() {
        return link;
    }

    protected final BlockPos core() {
        return link.core();
    }

    @Override
    public void bulwark$moved() {
        if (LinkAccess.GRANDFATHERED.equals(author)) {
            author = LinkAccess.NOBODY;
        }
        accessTick = Long.MIN_VALUE / 2;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ModuleLinks.loaded(this);
    }

    public void usedBy(ServerPlayer player) {
        BlockEntity owner = level instanceof ServerLevel sl
                ? FieldAccessService.loaded(sl, core() != null ? core() : FieldGuard.coreBeside(sl, worldPosition)) : null;
        String next = LinkAccess.author(owner == null ? null : FieldAccessService.check(owner, player),
                owner == null ? null : PassageStore.owner(owner), player.getUUID());
        if (!next.equals(author)) {
            author = next;
            setChanged();
        }
        accessTick = Long.MIN_VALUE / 2;
    }

    void disown() {
        author = LinkAccess.NOBODY;
        accessTick = Long.MIN_VALUE / 2;
        setChanged();
    }

    public boolean mayBeUsedBy(net.minecraft.world.entity.player.Player player) {
        if (!(level instanceof ServerLevel sl)) {
            return true;
        }
        if (!(player instanceof ServerPlayer p) || !FieldAccessService.mayEditModule(sl, worldPosition, p)) {
            return false;
        }
        usedBy(p);
        return true;
    }

    protected boolean mayCommand(ServerLevel sl, long now) {
        if (now - accessTick >= ACCESS_TICKS || now < accessTick) {
            BlockEntity be = FieldAccessService.loaded(sl, core());
            if (be != null) {
                accessTick = now;
                String settled = LinkAccess.settle(PassageStore.owner(be), author);
                if (!settled.equals(author)) {
                    author = settled;
                    setChanged();
                }
                boolean refuse = !LinkAccess.accepted(PassageStore.owner(be), PassageStore.trusted(be), author);
                if (refuse != denied) {
                    denied = refuse;
                    sendData();
                }
            }
        }
        return !denied;
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        link.read(tag, "Core");
        denied = tag.getBoolean("Denied");
        if (tag.contains("Author")) {
            author = LinkAccess.read(tag.getString("Author"));
        } else if (!clientPacket && level == null) {
            author = LinkAccess.GRANDFATHERED;
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        link.write(tag, "Core");
        tag.putBoolean("Denied", denied);
        if (!clientPacket && !LinkAccess.GRANDFATHERED.equals(author)) {
            tag.putString("Author", author);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        GoggleText.module(type, bulwark$field(), tooltip, isPlayerSneaking);
        if (denied) {
            tooltip.add(line(Component.translatable("create_bulwark.access.link_ignored").withStyle(ChatFormatting.RED)));
        }
        return true;
    }

    public List<Component> brief() {
        return List.of();
    }

    protected static Component line(Component c) {
        return Component.literal("    ").append(c);
    }
}
