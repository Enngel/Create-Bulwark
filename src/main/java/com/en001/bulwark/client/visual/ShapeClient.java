package com.en001.bulwark.client.visual;

import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.shape.ShapeKind;
import com.en001.bulwark.shape.ShapeMesh;
import com.en001.bulwark.shape.ShapeMesher;
import com.en001.bulwark.shape.ShapeSpec;
import net.minecraft.core.BlockPos;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ShapeClient {
    public static final int RENDER_TRIANGLES = 12000;
    private static final Map<BlockPos, Entry> CACHE = new ConcurrentHashMap<>();

    private record Entry(long key, MeshData mesh, ShapeSpec spec) {
    }

    private ShapeClient() {
    }

    public static ShapeSpec shape(CoreStatusPayload p) {
        if (p == null || p.shapeKind() < 0 || p.shapeKind() >= ShapeKind.values().length) {
            return null;
        }
        ShapeKind kind = ShapeKind.values()[p.shapeKind()];
        return kind == ShapeKind.HULL ? null : ShapeSpec.fromArray(kind, p.shapeParams());
    }

    public static MeshData mesh(BlockPos pos, CoreStatusPayload p) {
        ShapeSpec s = shape(p);
        if (s == null) {
            forget(pos);
            return null;
        }
        long key = s.key();
        Entry e = CACHE.get(pos);
        if (e != null && e.key() == key) {
            return e.mesh();
        }
        MeshData m = toMeshData(ShapeMesher.mesh(s, RENDER_TRIANGLES, 0.35), key);
        CACHE.put(pos.immutable(), new Entry(key, m, s));
        return m;
    }

    static ShapeSpec spec(BlockPos pos) {
        Entry e = CACHE.get(pos);
        return e == null ? null : e.spec();
    }

    static MeshData toMeshData(ShapeMesh m, long version) {
        return new MeshData(version, m.count(), m.px(), m.py(), m.pz(), m.nx(), m.ny(), m.nz(), m.vnx(), m.vny(), m.vnz(), m.tu(), m.tv());
    }

    public static void forget(BlockPos pos) {
        CACHE.remove(pos);
    }

    public static void clear() {
        CACHE.clear();
    }
}
