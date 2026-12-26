package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record HullMeshPayload(BlockPos pos, long version, int count, float[] tris) implements CustomPacketPayload {
    public static final int MAX_TRIANGLES = 8192;

    public static final Type<HullMeshPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "hull_mesh"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HullMeshPayload> STREAM_CODEC = StreamCodec.of(
            HullMeshPayload::write, HullMeshPayload::read);

    public static HullMeshPayload of(BlockPos pos, long version, double[] tris, int count) {
        int n = tris == null ? 0 : Math.max(0, Math.min(Math.min(count, MAX_TRIANGLES), tris.length / 9));
        float[] f = new float[n * 9];
        for (int i = 0; i < f.length; i++) {
            f[i] = (float) tris[i];
        }
        return new HullMeshPayload(pos.immutable(), version, n, f);
    }

    public static HullMeshPayload clear(BlockPos pos) {
        return new HullMeshPayload(pos.immutable(), Long.MIN_VALUE, 0, new float[0]);
    }

    private static void write(RegistryFriendlyByteBuf b, HullMeshPayload p) {
        b.writeBlockPos(p.pos);
        b.writeLong(p.version);
        b.writeVarInt(p.count);
        for (int i = 0; i < p.count * 9; i++) {
            b.writeFloat(p.tris[i]);
        }
    }

    private static HullMeshPayload read(RegistryFriendlyByteBuf b) {
        BlockPos pos = b.readBlockPos();
        long version = b.readLong();
        int count = b.readVarInt();
        if (count < 0 || count > MAX_TRIANGLES) {
            throw new IllegalArgumentException("Hull mesh with " + count + " triangles (at most " + MAX_TRIANGLES + ")");
        }
        float[] tris = new float[count * 9];
        for (int i = 0; i < tris.length; i++) {
            tris[i] = b.readFloat();
        }
        return new HullMeshPayload(pos, version, count, tris);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
