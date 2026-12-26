package com.en001.bulwark.client.map;

import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.client.block.BlockLook;
import com.en001.bulwark.client.visual.DistantFields;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.shape.ShapeKind;
import com.en001.bulwark.shape.ShapeSpec;
import com.en001.bulwark.visibility.Barrier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class FieldMap {
    public static final int REGION_BITS = 9;
    static final double DASH = 3.0;
    private static final Set<ShapeKind> MAPPED = EnumSet.of(ShapeKind.SPHERE, ShapeKind.DOME);

    record Style(boolean fieldColor, int color, int outlineAlpha, int fillAlpha) {
        static Style current() {
            return new Style(BulwarkClientConfig.b(BulwarkClientConfig.MAP_FIELD_COLOR, true),
                    BulwarkClientConfig.i(BulwarkClientConfig.MAP_COLOR, 0x5AC8FA) & 0xFFFFFF,
                    percent(BulwarkClientConfig.i(BulwarkClientConfig.MAP_OUTLINE_OPACITY, 70)),
                    percent(BulwarkClientConfig.i(BulwarkClientConfig.MAP_FILL_OPACITY, 12)));
        }

        private static int percent(int p) {
            return Math.round(Math.max(0, Math.min(100, p)) * 2.55f);
        }
    }

    record Field(int x, int z, ShapeSpec shape, int minX, int minZ, int maxX, int maxZ, int outline, int fill,
                 boolean dashed) {
        static Field of(BlockPos pos, ShapeSpec shape, int rgb, Style style, boolean dashed) {
            double[] b = shape.bounds();
            return new Field(pos.getX(), pos.getZ(), shape,
                    (int) Math.floor(pos.getX() + b[0]), (int) Math.floor(pos.getZ() + b[2]),
                    (int) Math.ceil(pos.getX() + b[3]), (int) Math.ceil(pos.getZ() + b[5]),
                    argb(rgb, style.outlineAlpha()), argb(rgb, style.fillAlpha()), dashed);
        }

        boolean covers(int bx, int bz) {
            return shape.footprint(bx + 0.5 - x, bz + 0.5 - z);
        }

        boolean edge(int bx, int bz) {
            return !covers(bx + 1, bz) || !covers(bx - 1, bz) || !covers(bx, bz + 1) || !covers(bx, bz - 1);
        }

        boolean dashOn(int bx, int bz) {
            if (!dashed) {
                return true;
            }
            double dx = bx + 0.5 - x - shape.cx(), dz = bz + 0.5 - z - shape.cz();
            double arc = (Math.atan2(dz, dx) + Math.PI) * Math.sqrt(dx * dx + dz * dz);
            return ((long) Math.floor(arc / DASH) & 1) == 0;
        }

        boolean touchesChunk(int cx, int cz) {
            int x0 = cx << 4, z0 = cz << 4;
            return x0 + 16 >= minX && x0 - 1 <= maxX && z0 + 16 >= minZ && z0 - 1 <= maxZ;
        }

        int key() {
            return Objects.hash(x, z, shape, outline, fill, dashed);
        }
    }

    record Snapshot(ResourceKey<Level> dimension, Map<Long, Field[]> regions, Map<Long, Integer> hashes) {
        static final Snapshot EMPTY = new Snapshot(null, Map.of(), Map.of());

        static Snapshot of(ResourceKey<Level> dimension, List<Field> fields) {
            Map<Long, List<Field>> byRegion = new HashMap<>();
            for (Field f : fields) {
                for (int rx = (f.minX() - 1) >> REGION_BITS; rx <= (f.maxX() + 1) >> REGION_BITS; rx++) {
                    for (int rz = (f.minZ() - 1) >> REGION_BITS; rz <= (f.maxZ() + 1) >> REGION_BITS; rz++) {
                        byRegion.computeIfAbsent(region(rx, rz), k -> new ArrayList<>()).add(f);
                    }
                }
            }
            Map<Long, Field[]> regions = new HashMap<>();
            Map<Long, Integer> hashes = new HashMap<>();
            byRegion.forEach((key, list) -> {
                Field[] array = list.toArray(Field[]::new);
                int h = 1;
                for (Field f : array) {
                    h = 31 * h + f.key();
                }
                regions.put(key, array);
                hashes.put(key, h == 0 ? 1 : h);
            });
            return new Snapshot(dimension, Map.copyOf(regions), Map.copyOf(hashes));
        }

        Field[] fields(ResourceKey<Level> dim, int rx, int rz) {
            return dim != null && dim.equals(dimension) ? regions.get(region(rx, rz)) : null;
        }
    }

    public record Change(boolean all, long[] regions) {
        public static final Change NONE = new Change(false, new long[0]);
        public static final Change ALL = new Change(true, new long[0]);

        public boolean isEmpty() {
            return !all && regions.length == 0;
        }
    }

    private static volatile Snapshot current = Snapshot.EMPTY;
    private static int seenChanges;
    private static Style seenStyle;

    private FieldMap() {
    }

    public static Change refresh() {
        Minecraft mc = Minecraft.getInstance();
        ResourceKey<Level> dim = mc.level == null ? null : mc.level.dimension();
        Style style = Style.current();
        Snapshot old = current;
        int changes = DistantFields.changes();
        boolean restyled = !style.equals(seenStyle) || !Objects.equals(dim, old.dimension());
        if (!restyled && changes == seenChanges) {
            return Change.NONE;
        }
        seenChanges = changes;
        seenStyle = style;
        List<Field> fields = new ArrayList<>();
        if (dim != null) {
            for (DistantFields.Known k : DistantFields.known()) {
                Field f = field(k, style);
                if (f != null) {
                    fields.add(f);
                }
            }
        }
        Snapshot next = Snapshot.of(dim, fields);
        current = next;
        return restyled ? Change.ALL : changed(old, next);
    }

    public static void clear() {
        current = Snapshot.EMPTY;
        seenStyle = null;
    }

    private static Field field(DistantFields.Known k, Style style) {
        ShapeSpec shape = k.shape();
        CoreStatusPayload status = k.status();
        if (!k.onMap() || shape == null || status == null || !MAPPED.contains(shape.kind()) || !k.up()) {
            return null;
        }
        int rgb = style.fieldColor() ? BlockLook.fieldColor(status) : style.color();
        return Field.of(k.pos(), shape, rgb, style, !Barrier.solid(status.passExtras()));
    }

    static Change changed(Snapshot old, Snapshot next) {
        Set<Long> keys = new HashSet<>(old.hashes().keySet());
        keys.addAll(next.hashes().keySet());
        keys.removeIf(k -> Arrays.equals(old.regions().get(k), next.regions().get(k)));
        return keys.isEmpty() ? Change.NONE : new Change(false, keys.stream().mapToLong(Long::longValue).toArray());
    }

    public static boolean regionHasFields(ResourceKey<Level> dim, int rx, int rz) {
        return current.fields(dim, rx, rz) != null;
    }

    public static int regionHash(ResourceKey<Level> dim, int rx, int rz) {
        Snapshot s = current;
        Integer h = dim != null && dim.equals(s.dimension()) ? s.hashes().get(region(rx, rz)) : null;
        return h == null ? 0 : h;
    }

    public static boolean chunkHasFields(ResourceKey<Level> dim, int cx, int cz) {
        Field[] fields = current.fields(dim, cx >> (REGION_BITS - 4), cz >> (REGION_BITS - 4));
        if (fields != null) {
            for (Field f : fields) {
                if (f.touchesChunk(cx, cz)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean paintChunk(ResourceKey<Level> dim, int cx, int cz, int[] out) {
        return paint(current.fields(dim, cx >> (REGION_BITS - 4), cz >> (REGION_BITS - 4)), cx, cz, out);
    }

    static boolean paint(Field[] fields, int cx, int cz, int[] out) {
        Arrays.fill(out, 0, 256, 0);
        if (fields == null) {
            return false;
        }
        int x0 = cx << 4, z0 = cz << 4;
        boolean any = false;
        for (Field f : fields) {
            if (!f.touchesChunk(cx, cz)) {
                continue;
            }
            if (f.covers(x0 - 1, z0 - 1) && f.covers(x0 + 16, z0 - 1) && f.covers(x0 - 1, z0 + 16) && f.covers(x0 + 16, z0 + 16)) {
                any |= fillEmpty(out, f.fill());
                continue;
            }
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int bx = x0 + x, bz = z0 + z, i = z << 4 | x;
                    if (!f.covers(bx, bz)) {
                        continue;
                    }
                    if (f.edge(bx, bz) && f.dashOn(bx, bz) && f.outline() != 0) {
                        out[i] = f.outline();
                        any = true;
                    } else if (out[i] == 0 && f.fill() != 0) {
                        out[i] = f.fill();
                        any = true;
                    }
                }
            }
        }
        return any;
    }

    private static boolean fillEmpty(int[] out, int color) {
        if (color == 0) {
            return false;
        }
        for (int i = 0; i < 256; i++) {
            if (out[i] == 0) {
                out[i] = color;
            }
        }
        return true;
    }

    static int argb(int rgb, int alpha) {
        return alpha <= 0 ? 0 : alpha << 24 | rgb & 0xFFFFFF;
    }

    static void set(Snapshot s) {
        current = s;
    }

    public static long region(int rx, int rz) {
        return (long) rx << 32 | rz & 0xFFFFFFFFL;
    }

    public static int regionX(long region) {
        return (int) (region >> 32);
    }

    public static int regionZ(long region) {
        return (int) region;
    }
}
