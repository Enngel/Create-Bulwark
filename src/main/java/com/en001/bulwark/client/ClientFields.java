package com.en001.bulwark.client;

import com.en001.bulwark.client.visual.MeshData;
import com.en001.bulwark.client.visual.ShapeClient;
import com.en001.bulwark.network.CoreStatusPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public final class ClientFields {
    public record Shell(BlockPos pos, long version, int count, float[] px, float[] py, float[] pz,
                        float[] nx, float[] ny, float[] nz, AABB localBounds) {
        public AABB bounds() {
            return localBounds.move(pos.getX(), pos.getY(), pos.getZ());
        }
    }

    private static final Set<BlockEntity> LOADED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<BlockPos, Shell> SKIN_SHELLS = new java.util.HashMap<>();
    static volatile Consumer<BlockEntity> onRemove = be -> {};

    private ClientFields() {
    }

    public static synchronized void add(BlockEntity be) {
        LOADED.add(be);
    }

    public static synchronized void remove(BlockEntity be) {
        LOADED.remove(be);
        SKIN_SHELLS.remove(be.getBlockPos());
        ShapeClient.forget(be.getBlockPos());
        onRemove.accept(be);
    }

    public static synchronized void clear() {
        LOADED.clear();
        SKIN_SHELLS.clear();
    }

    public static synchronized List<BlockEntity> active(Level level) {
        if (LOADED.isEmpty()) {
            return List.of();
        }
        List<BlockEntity> out = new ArrayList<>(LOADED.size());
        for (BlockEntity be : LOADED) {
            if (be.isRemoved() || be.getLevel() != level) {
                continue;
            }
            var state = be.getBlockState();
            if (state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT)
                    && ClientCoreCache.governs(be.getBlockPos())) {
                out.add(be);
            }
        }
        return out;
    }

    public static Shell shell(BlockPos pos) {
        CoreStatusPayload status = ClientCoreCache.get(pos);
        if (status == null) {
            return null;
        }
        MeshData m = ShapeClient.mesh(pos, status);
        if (m != null) {
            return fromMesh(pos, m);
        }
        ClientHullMeshes.Skin skin = ClientHullMeshes.get(pos);
        if (skin == null) {
            return null;
        }
        synchronized (ClientFields.class) {
            Shell s = SKIN_SHELLS.get(pos);
            if (s == null || s.version() != skin.version()) {
                s = fromSkin(pos, skin);
                SKIN_SHELLS.put(pos.immutable(), s);
            }
            return s;
        }
    }

    static Shell fromMesh(BlockPos pos, MeshData m) {
        return new Shell(pos, m.version(), m.count(), m.px(), m.py(), m.pz(), m.nx(), m.ny(), m.nz(),
                bounds(m.count(), m.px(), m.py(), m.pz()));
    }

    static Shell fromSkin(BlockPos pos, ClientHullMeshes.Skin skin) {
        int n = skin.count();
        float[] t = skin.tris();
        float[] px = new float[n * 3], py = new float[n * 3], pz = new float[n * 3];
        float[] nx = new float[n], ny = new float[n], nz = new float[n];
        for (int i = 0; i < n; i++) {
            int o = i * 9;
            for (int k = 0; k < 3; k++) {
                px[i * 3 + k] = t[o + k * 3];
                py[i * 3 + k] = t[o + k * 3 + 1];
                pz[i * 3 + k] = t[o + k * 3 + 2];
            }
            double ux = t[o + 3] - t[o], uy = t[o + 4] - t[o + 1], uz = t[o + 5] - t[o + 2];
            double vx = t[o + 6] - t[o], vy = t[o + 7] - t[o + 1], vz = t[o + 8] - t[o + 2];
            double cx = uy * vz - uz * vy, cy = uz * vx - ux * vz, cz = ux * vy - uy * vx;
            double l = Math.sqrt(cx * cx + cy * cy + cz * cz);
            if (l > 1.0e-12) {
                nx[i] = (float) (cx / l);
                ny[i] = (float) (cy / l);
                nz[i] = (float) (cz / l);
            }
        }
        return new Shell(pos.immutable(), skin.version(), n, px, py, pz, nx, ny, nz, bounds(n, px, py, pz));
    }

    private static AABB bounds(int n, float[] px, float[] py, float[] pz) {
        if (n <= 0) {
            return new AABB(0, 0, 0, 0, 0, 0);
        }
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (int v = 0; v < n * 3; v++) {
            minX = Math.min(minX, px[v]);
            minY = Math.min(minY, py[v]);
            minZ = Math.min(minZ, pz[v]);
            maxX = Math.max(maxX, px[v]);
            maxY = Math.max(maxY, py[v]);
            maxZ = Math.max(maxZ, pz[v]);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static double firstEntering(Shell s, double ox, double oy, double oz, double dx, double dy, double dz) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < s.count(); i++) {
            if (s.nx()[i] * dx + s.ny()[i] * dy + s.nz()[i] * dz >= 0) {
                continue;
            }
            double hit = rayTriangle(s, i, ox, oy, oz, dx, dy, dz);
            if (hit >= 0 && hit <= 1 && hit < best) {
                best = hit;
            }
        }
        return best;
    }

    public static double rayTriangle(Shell s, int i, double ox, double oy, double oz, double dx, double dy, double dz) {
        int a = i * 3, b = a + 1, c = a + 2;
        float[] px = s.px(), py = s.py(), pz = s.pz();
        double e1x = px[b] - px[a], e1y = py[b] - py[a], e1z = pz[b] - pz[a];
        double e2x = px[c] - px[a], e2y = py[c] - py[a], e2z = pz[c] - pz[a];
        double qx0 = dy * e2z - dz * e2y, qy0 = dz * e2x - dx * e2z, qz0 = dx * e2y - dy * e2x;
        double det = e1x * qx0 + e1y * qy0 + e1z * qz0;
        if (Math.abs(det) < 1.0e-12) {
            return -1;
        }
        double inv = 1.0 / det;
        double tx = ox - px[a], ty = oy - py[a], tz = oz - pz[a];
        double u = (tx * qx0 + ty * qy0 + tz * qz0) * inv;
        if (u < 0 || u > 1) {
            return -1;
        }
        double qx = ty * e1z - tz * e1y, qy = tz * e1x - tx * e1z, qz = tx * e1y - ty * e1x;
        double v = (dx * qx + dy * qy + dz * qz) * inv;
        if (v < 0 || u + v > 1) {
            return -1;
        }
        return (e2x * qx + e2y * qy + e2z * qz) * inv;
    }
}
