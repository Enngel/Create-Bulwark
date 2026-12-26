package com.en001.bwprobe;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.List;
import java.util.Set;

record Guest(ServerPlayer player, EmbeddedChannel line) {
    static Guest join(ServerLevel level, String name) {
        var server = level.getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(java.util.UUID.nameUUIDFromBytes(name.getBytes()), name), false);
        ServerPlayer player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel line = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.CREATIVE);
        return new Guest(player, line);
    }

    int read(Set<String> names, List<String> problems) {
        int bytes = 0;
        player.connection.chunkSender.onChunkBatchReceivedByClient(64);
        for (Object sent = line.readOutbound(); sent != null; sent = line.readOutbound()) {
            if (sent instanceof BundlePacket<?> bundle) {
                for (Object p : bundle.subPackets()) {
                    bytes += write((Packet<?>) p, names, problems);
                }
            } else if (sent instanceof Packet<?> p) {
                bytes += write(p, names, problems);
            }
        }
        return bytes;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private int write(Packet<?> packet, Set<String> names, List<String> problems) {
        String name = packet instanceof ClientboundCustomPayloadPacket c ? c.payload().type().id().toString() : packet.type().id().toString();
        if (name.startsWith("create_bulwark:")) {
            names.add(name.substring(15));
        }
        var protocol = GameProtocols.CLIENTBOUND_TEMPLATE.bind(buf -> new RegistryFriendlyByteBuf(buf, player.registryAccess(),
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE));
        var buf = Unpooled.buffer();
        try {
            ((net.minecraft.network.codec.StreamCodec) protocol.codec()).encode(buf, packet);
            int size = buf.readableBytes();
            protocol.codec().decode(buf);
            if (buf.readableBytes() > 0 || size > 1 << 20) {
                problems.add(name + ": " + size + " bytes, " + buf.readableBytes() + " not read");
            }
            return name.startsWith("create_bulwark:") ? size : 0;
        } catch (RuntimeException e) {
            Throwable cause = e;
            while (cause.getCause() != null) {
                cause = cause.getCause();
            }
            problems.add(name + ": " + cause);
            return 0;
        } finally {
            buf.release();
        }
    }

    void leave() {
        player.getServer().getPlayerList().remove(player);
    }
}
