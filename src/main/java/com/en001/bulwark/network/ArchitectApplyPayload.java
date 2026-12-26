package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.architect.ArchitectTableBlockEntity;
import com.en001.bulwark.content.module.PatternProjectorBlockEntity;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.ConfigMerge;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.FieldAccessService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public record ArchitectApplyPayload(BlockPos table, boolean look, String style, int color, float opacity, float speed, float scale,
                                    boolean shape, String shapeType, float size, float power, byte tuning, byte sectors,
                                    boolean setOffset, byte offX, byte offY, byte offZ, byte brownout, byte priority,
                                    boolean baseSizeOnShip, float baseSize, byte protocol)
        implements CustomPacketPayload {
    public ArchitectApplyPayload(BlockPos table, boolean look, String style, int color, float opacity, float speed, float scale,
                                 boolean shape, String shapeType, float size, float power, byte tuning, byte sectors,
                                 boolean setOffset, byte offX, byte offY, byte offZ, byte brownout, byte priority,
                                 boolean baseSizeOnShip, float baseSize) {
        this(table, look, style, color, opacity, speed, scale, shape, shapeType, size, power, tuning, sectors, setOffset, offX, offY, offZ,
                brownout, priority, baseSizeOnShip, baseSize, (byte) 0);
    }

    public ArchitectApplyPayload(BlockPos table, boolean look, String style, int color, float opacity, float speed, float scale,
                                 boolean shape, String shapeType, float size, float power, byte tuning, byte sectors,
                                 boolean setOffset, byte offX, byte offY, byte offZ) {
        this(table, look, style, color, opacity, speed, scale, shape, shapeType, size, power, tuning, sectors, setOffset, offX, offY, offZ,
                (byte) 0, (byte) 0, false, Float.NaN);
    }

    public ArchitectApplyPayload(BlockPos table, boolean look, String style, int color, float opacity, float speed, float scale,
                                 boolean shape, String shapeType, float size, float power, byte tuning, byte sectors) {
        this(table, look, style, color, opacity, speed, scale, shape, shapeType, size, power, tuning, sectors, false, (byte) 0, (byte) 0, (byte) 0);
    }

    public static final byte SECTORS_KEEP = 0, SECTORS_OFF = 1, SECTORS_ON = 2;

    public ArchitectApplyPayload(BlockPos table, boolean look, String style, int color, float opacity, float speed, float scale,
                                 boolean shape, String shapeType, float size, float power, byte tuning) {
        this(table, look, style, color, opacity, speed, scale, shape, shapeType, size, power, tuning, SECTORS_KEEP);
    }

    public static final Type<ArchitectApplyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "architect_apply"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArchitectApplyPayload> STREAM_CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeBlockPos(p.table);
                b.writeBoolean(p.look);
                WireText.write(b, p.style, 128);
                b.writeInt(p.color);
                b.writeFloat(p.opacity);
                b.writeFloat(p.speed);
                b.writeFloat(p.scale);
                b.writeBoolean(p.shape);
                WireText.write(b, p.shapeType, 128);
                b.writeFloat(p.size);
                b.writeFloat(p.power);
                b.writeByte(p.tuning);
                b.writeByte(p.sectors);
                b.writeBoolean(p.setOffset);
                b.writeByte(p.offX);
                b.writeByte(p.offY);
                b.writeByte(p.offZ);
                b.writeByte(p.brownout);
                b.writeByte(p.priority);
                b.writeBoolean(p.baseSizeOnShip);
                b.writeFloat(p.baseSize);
                b.writeByte(p.protocol);
            },
            b -> new ArchitectApplyPayload(b.readBlockPos(), b.readBoolean(), b.readUtf(128), b.readInt(), b.readFloat(), b.readFloat(),
                    b.readFloat(), b.readBoolean(), b.readUtf(128), b.readFloat(), b.readFloat(), b.readByte(), b.readByte(),
                    b.readBoolean(), b.readByte(), b.readByte(), b.readByte(), b.readByte(), b.readByte(), b.readBoolean(), b.readFloat(), b.readByte()));

    public static final int MIN_TICKS = 4;
    private static final Map<UUID, Long> LAST = new HashMap<>();

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static boolean throttle(UUID player, long now) {
        Long last = LAST.get(player);
        if (last != null && now - last < MIN_TICKS && now >= last) {
            return false;
        }
        if (LAST.size() > 512) {
            LAST.clear();
        }
        LAST.put(player, now);
        return true;
    }

    public static void clear() {
        LAST.clear();
    }

    static String cleanStyle(String s) {
        if (s == null || s.isEmpty() || s.length() > 120) {
            return "";
        }
        ResourceLocation id = ResourceLocation.tryParse(s);
        return id == null ? "" : id.toString();
    }

    static BlockEntity coreFor(IPayloadContext ctx, BlockPos table, boolean edit) {
        if (!(ctx.player() instanceof ServerPlayer sp) || !FieldAccessService.inReach(sp, table, 8)) {
            return null;
        }
        ServerLevel level = sp.serverLevel();
        BlockEntity be = FieldAccessService.loaded(level, table) instanceof ArchitectTableBlockEntity t
                ? FieldAccessService.loaded(level, t.bulwark$core()) : null;
        if (!(be instanceof BulwarkCoreHolder holder) || !table.equals(holder.bulwark$assembly().tablePos())) {
            if (edit) {
                sp.displayClientMessage(Component.translatable("create_bulwark.architect.not_connected").withStyle(ChatFormatting.GOLD), false);
            }
            return null;
        }
        return !edit || FieldAccessService.canBuild(sp, table) && FieldAccessService.mayEdit(be, sp) ? be : null;
    }

    boolean hasEdits() {
        return look || shape || setOffset || sectors == SECTORS_ON || sectors == SECTORS_OFF;
    }

    public static void handle(ArchitectApplyPayload p, IPayloadContext ctx) {
        if (!p.hasEdits()) {
            return;
        }
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel level)) {
                return;
            }
            if (!throttle(sp.getUUID(), level.getGameTime())) {
                return;
            }
            var coreEntity = coreFor(ctx, p.table, true);
            if (!(coreEntity instanceof BulwarkCoreHolder holder)) {
                return;
            }
            CoreAssembly a = holder.bulwark$assembly();
            if (p.look) {
                BlockPos pp = a.projectorPos();
                boolean byCard = pp != null && (!(FieldAccessService.loaded(level, pp) instanceof PatternProjectorBlockEntity proj)
                        || !proj.cardStyle().isEmpty());
                if (!byCard) {
                    a.writeStyleId(cleanStyle(p.style));
                }
                a.writeLook(p.color, p.opacity, p.speed, p.scale);
            }
            if (p.shape) {
                String want = p.shapeType == null ? "" : p.shapeType;
                ConfigMerge.TypeLock lock = a.typeLock();
                if (!want.equals(a.shape().typeId()) && lock != null && lock != ConfigMerge.TypeLock.CARD) {
                    sp.displayClientMessage(Component.translatable(lock == ConfigMerge.TypeLock.NEEDS_CARD
                            ? "create_bulwark.architect.needs_card" : "create_bulwark.architect.no_lens").withStyle(ChatFormatting.GOLD), true);
                }
                a.writeShapeSize(p.size);
                if (coreEntity instanceof com.en001.bulwark.field.ShieldSizing sizing) {
                    sizing.bulwark$setBaseSize(p.baseSizeOnShip, p.baseSize);
                }
                if (p.power > 0) {
                    a.setPower(p.power);
                    a.setTuning(com.en001.bulwark.core.Tuning.byId(p.tuning));
                    var policies = com.en001.bulwark.core.EnergyBudget.Brownout.values();
                    if (p.brownout > 0 && p.brownout <= policies.length) {
                        a.setBrownout(policies[p.brownout - 1]);
                    }
                    var priorities = com.en001.bulwark.core.EnergyBudget.PulsePriority.values();
                    if (p.priority > 0 && p.priority <= priorities.length) {
                        a.setPulsePriority(priorities[p.priority - 1]);
                    }
                    if (p.protocol > 0 && p.protocol <= com.en001.bulwark.core.Protocol.values().length) {
                        a.setProtocol(com.en001.bulwark.core.Protocol.byOrdinal(p.protocol - 1));
                    }
                }
            }
            if (p.setOffset) {
                a.writeOffset(p.offX, p.offY, p.offZ);
            }
            if (p.sectors == SECTORS_ON || p.sectors == SECTORS_OFF) {
                a.setSectorMode(p.sectors == SECTORS_ON);
            }
            coreEntity.setChanged();
            a.forceSync();
        });
    }
}
