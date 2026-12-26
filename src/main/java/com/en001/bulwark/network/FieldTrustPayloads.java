package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.core.io.ComputerAccess;
import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class FieldTrustPayloads {
    public static final byte LIST = 0, ADD = 1, REMOVE = 2;
    private static final String COMPUTER = "@";
    private static final int MAX_ENTRIES = 64 + ComputerAccess.MAX;

    private FieldTrustPayloads() {
    }

    public record Request(BlockPos table, byte action, String name) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "field_trust"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeBlockPos(p.table);
                    b.writeByte(p.action);
                    b.writeUtf(p.name == null ? "" : p.name, 16);
                },
                b -> new Request(b.readBlockPos(), b.readByte(), b.readUtf(16)));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static int computerOf(String entry) {
        try {
            return entry.startsWith(COMPUTER) ? Math.max(-1, Integer.parseInt(entry.substring(1))) : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static Component label(String entry) {
        int computer = computerOf(entry);
        return computer < 0 ? Component.literal(entry) : Component.translatable("create_bulwark.computer.entry", String.valueOf(computer));
    }

    public record TrustList(BlockPos core, String owner, List<String> trusted) implements CustomPacketPayload {
        public static final Type<TrustList> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "field_trust_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TrustList> STREAM_CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeBlockPos(p.core);
                    WireText.write(b, p.owner, 32);
                    int n = Math.min(MAX_ENTRIES, p.trusted.size());
                    b.writeVarInt(n);
                    for (int i = 0; i < n; i++) {
                        WireText.write(b, p.trusted.get(i), 32);
                    }
                },
                b -> {
                    BlockPos core = b.readBlockPos();
                    String owner = b.readUtf(32);
                    int n = Math.min(MAX_ENTRIES, Math.max(0, b.readVarInt()));
                    List<String> l = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        l.add(b.readUtf(32));
                    }
                    return new TrustList(core, owner, List.copyOf(l));
                });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static final java.util.Map<BlockPos, TrustList> CLIENT = new java.util.concurrent.ConcurrentHashMap<>();

    public static void register(PayloadRegistrar r) {
        r.playToServer(Request.TYPE, Request.STREAM_CODEC, FieldTrustPayloads::handle);
        r.playToClient(TrustList.TYPE, TrustList.STREAM_CODEC, (p, ctx) -> ctx.enqueueWork(() -> CLIENT.put(p.core(), p)));
    }

    static void handle(Request p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel level)) {
                return;
            }
            BlockEntity core = ArchitectApplyPayload.coreFor(ctx, p.table, false);
            if (!(core instanceof BulwarkCoreHolder) || (p.action != LIST && p.action != ADD && p.action != REMOVE)
                    || p.action == LIST && RequestLimit.tooSoon(sp, RequestLimit.Kind.TRUST)) {
                return;
            }
            if (!FieldAccessService.canBuild(sp, p.table) || !FieldAccessService.mayManageTrust(core, sp)) {
                PacketDistributor.sendToPlayer(sp, new TrustList(core.getBlockPos(), "", List.of()));
                return;
            }
            if (p.action == ADD || p.action == REMOVE) {
                int computer = p.action == REMOVE ? computerOf(p.name) : -1;
                String err = computer < 0 ? change(level.getServer(), core, sp, p.action == ADD, p.name)
                        : ComputerAccess.revoke(core, computer) ? null : "create_bulwark.trust.unchanged";
                sp.displayClientMessage(Component.translatable(err != null ? err : p.action == ADD ? "create_bulwark.trust.added"
                        : "create_bulwark.trust.removed", label(p.name)).withStyle(err != null ? ChatFormatting.RED : ChatFormatting.GREEN), true);
            }
            TrustList players = list(level.getServer(), core);
            List<String> all = new ArrayList<>(players.trusted());
            ComputerAccess.approved(core).forEach(id -> all.add(COMPUTER + id));
            PacketDistributor.sendToPlayer(sp, new TrustList(players.core(), players.owner(), List.copyOf(all)));
        });
    }

    public static String change(MinecraftServer server, BlockEntity core, ServerPlayer by, boolean add, String name) {
        if (by != null && !FieldAccessService.mayManageTrust(core, by)) {
            return "create_bulwark.trust.not_owner";
        }
        Set<UUID> s = new LinkedHashSet<>(PassageStore.trusted(core));
        UUID who;
        if (by == null) {
            who = uuidOf(server, name);
        } else if (add) {
            ServerPlayer target = server.getPlayerList().getPlayerByName(name);
            who = target == null ? null : target.getUUID();
        } else {
            who = s.stream().filter(id -> trustedName(server, id).equalsIgnoreCase(name)).findFirst().orElse(null);
        }
        if (who == null) {
            return "create_bulwark.trust.unknown_player";
        }
        if (add && !s.contains(who) && s.size() >= 64) {
            return "create_bulwark.trust.full";
        }
        boolean changed = add ? s.add(who) : s.remove(who);
        if (changed) {
            PassageStore.setTrusted(core, s);
        }
        return null;
    }

    public static TrustList list(MinecraftServer server, BlockEntity core) {
        UUID owner = PassageStore.owner(core);
        List<String> names = new ArrayList<>();
        for (UUID u : PassageStore.trusted(core)) {
            names.add(trustedName(server, u));
        }
        return new TrustList(core.getBlockPos(), owner == null ? "?" : nameOf(server, owner), List.copyOf(names));
    }

    static String trustedName(MinecraftServer server, UUID id) {
        String s = nameOf(server, id);
        return "?".equals(s) ? "#" + id.toString().substring(0, 13) : s;
    }

    static UUID uuidOf(MinecraftServer server, String name) {
        if (server == null || name == null || name.isBlank()) {
            return null;
        }
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            return online.getUUID();
        }
        try {
            Optional<GameProfile> g = server.getProfileCache() == null ? Optional.empty() : server.getProfileCache().get(name);
            return g.map(GameProfile::getId).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    static String nameOf(MinecraftServer server, UUID id) {
        if (server == null || id == null) {
            return "?";
        }
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) {
            return online.getGameProfile().getName();
        }
        try {
            return server.getProfileCache() == null ? "?" : server.getProfileCache().get(id).map(GameProfile::getName).orElse("?");
        } catch (Throwable t) {
            return "?";
        }
    }
}
