package com.en001.bulwark.shape;

import com.en001.bulwark.Bulwark;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;
import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.Map;

public final class ShipMeasure {
    public static final int MAX_BLOCKS = 200_000;
    private static final TagKey<Block> CLEARANCE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "hull_clearance"));
    private static final TagKey<Block> STRUCTURE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "hull_structure"));

    private enum Material { PLAIN, FITTING, CLEARANCE, STRUCTURE }

    private ShipMeasure() {
    }

    public static ServerSubLevel findSubLevel(ServerLevel level, BlockPos pos) {
        try {
            var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
            if (container == null || !container.inBounds(pos)) {
                return null;
            }
            var plot = container.getPlot(new net.minecraft.world.level.ChunkPos(pos));
            return plot != null && plot.contains(pos.getX() + 0.5, pos.getZ() + 0.5) && plot.getSubLevel() instanceof ServerSubLevel s ? s : null;
        } catch (Throwable t) {
            return null;
        }
    }

    public static BoundingBox3ic plotBounds(ServerSubLevel sub) {
        try {
            BoundingBox3ic b = sub.getPlot().getBoundingBox();
            return b == null || b.maxX() < b.minX() ? null : b;
        } catch (Throwable t) {
            return null;
        }
    }

    public static long plotKey(ServerSubLevel sub) {
        BoundingBox3ic b = plotBounds(sub);
        if (b == null) {
            return 0;
        }
        long h = 17;
        for (int v : new int[]{b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()}) {
            h = h * 31 + v;
        }
        return h;
    }

    public static AABB localObjectBounds(ServerSubLevel sub) {
        BoundingBox3ic b = plotBounds(sub);
        return b == null ? null : new AABB(b.minX(), b.minY(), b.minZ(), b.maxX() + 1.0, b.maxY() + 1.0, b.maxZ() + 1.0);
    }

    public static AABB worldObjectBounds(ServerSubLevel sub) {
        try {
            var b = sub.boundingBox();
            return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
        } catch (Throwable t) {
            return null;
        }
    }

    public static Measure measure(ServerLevel level, ServerSubLevel sub, BlockPos origin) {
        return measure(level, sub, origin, false, false);
    }

    static Measure measure(ServerLevel level, ServerSubLevel sub, BlockPos origin, boolean partialBlocks, boolean materials) {
        BoundingBox3ic b = plotBounds(sub);
        if (b == null) {
            return Measure.box(-1, -1, -1, 2, 2, 2);
        }
        int ox = origin.getX(), oy = origin.getY(), oz = origin.getZ();
        int cap = 4096;
        int[] xs = new int[cap], ys = new int[cap], zs = new int[cap];
        byte[] cells = partialBlocks ? new byte[cap] : null;
        Map<BlockState, Integer> profiles = partialBlocks ? new IdentityHashMap<>() : null;
        BitSet fittings = materials ? new BitSet() : null;
        BitSet clearance = materials ? new BitSet() : null;
        BitSet structure = materials ? new BitSet() : null;
        Map<BlockState, Material> kinds = materials ? new IdentityHashMap<>() : null;
        BlockPos.MutableBlockPos at = partialBlocks || materials ? new BlockPos.MutableBlockPos() : null;
        boolean hasPartial = false;
        int n = 0;
        int minY = Math.max(b.minY(), level.getMinBuildHeight()), maxY = Math.min(b.maxY(), level.getMaxBuildHeight() - 1);
        for (int cx = SectionPos.blockToSectionCoord(b.minX()); cx <= SectionPos.blockToSectionCoord(b.maxX()); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(b.minZ()); cz <= SectionPos.blockToSectionCoord(b.maxZ()); cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (int sy = SectionPos.blockToSectionCoord(minY); sy <= SectionPos.blockToSectionCoord(maxY); sy++) {
                    int idx = chunk.getSectionIndexFromSectionY(sy);
                    if (idx < 0 || idx >= chunk.getSectionsCount()) {
                        continue;
                    }
                    LevelChunkSection sec = chunk.getSection(idx);
                    if (sec == null || sec.hasOnlyAir()) {
                        continue;
                    }
                    int x0 = Math.max(b.minX(), cx << 4), x1 = Math.min(b.maxX(), (cx << 4) + 15);
                    int z0 = Math.max(b.minZ(), cz << 4), z1 = Math.min(b.maxZ(), (cz << 4) + 15);
                    int y0 = Math.max(minY, sy << 4), y1 = Math.min(maxY, (sy << 4) + 15);
                    for (int x = x0; x <= x1; x++) {
                        for (int y = y0; y <= y1; y++) {
                            for (int z = z0; z <= z1; z++) {
                                BlockState state = sec.getBlockState(x & 15, y & 15, z & 15);
                                if (state.isAir()) {
                                    continue;
                                }
                                if (n == MAX_BLOCKS) {
                                    Bulwark.LOG.debug("[Bulwark] ship at {} has over {} blocks: shaped by its plot box", origin, MAX_BLOCKS);
                                    return Measure.box(b.minX() - ox, b.minY() - oy, b.minZ() - oz, b.maxX() + 1 - ox, b.maxY() + 1 - oy, b.maxZ() + 1 - oz);
                                }
                                if (n == cap) {
                                    cap *= 2;
                                    xs = java.util.Arrays.copyOf(xs, cap);
                                    ys = java.util.Arrays.copyOf(ys, cap);
                                    zs = Arrays.copyOf(zs, cap);
                                    if (cells != null) {
                                        cells = Arrays.copyOf(cells, cap);
                                    }
                                }
                                xs[n] = x - ox;
                                ys[n] = y - oy;
                                zs[n] = z - oz;
                                if (cells != null) {
                                    int mask = 255;
                                    if (state.getBlock() instanceof SlabBlock || state.getBlock() instanceof StairBlock) {
                                        Integer saved = profiles.get(state);
                                        if (saved == null) {
                                            saved = halfCells(state.getShape(level, at.set(x, y, z)));
                                            profiles.put(state, saved);
                                        }
                                        mask = saved;
                                    }
                                    cells[n] = (byte) mask;
                                    hasPartial |= mask != 255;
                                }
                                if (fittings != null) {
                                    Material kind = kinds.get(state);
                                    if (kind == null) {
                                        kind = material(level, state, at.set(x, y, z));
                                        kinds.put(state, kind);
                                    }
                                    switch (kind) {
                                        case STRUCTURE -> structure.set(n);
                                        case CLEARANCE -> clearance.set(n);
                                        case FITTING -> fittings.set(n);
                                        case PLAIN -> { }
                                    }
                                }
                                n++;
                            }
                        }
                    }
                }
            }
        }
        return new Measure(xs, ys, zs, n, false, hasPartial ? cells : null, fittings, clearance, structure);
    }

    private static Material material(ServerLevel level, BlockState state, BlockPos pos) {
        if (state.is(STRUCTURE)) {
            return Material.STRUCTURE;
        }
        if (state.is(CLEARANCE)) {
            return Material.CLEARANCE;
        }
        if (state.hasBlockEntity()) {
            return Material.FITTING;
        }
        return state.getBlock() instanceof SlabBlock || state.getBlock() instanceof StairBlock
                || state.isCollisionShapeFullBlock(level, pos) ? Material.PLAIN : Material.FITTING;
    }

    static int halfCells(VoxelShape shape) {
        int mask = 0;
        for (AABB box : shape.toAabbs()) {
            int x0 = halfIndex(box.minX), x1 = halfIndex(box.maxX);
            int y0 = halfIndex(box.minY), y1 = halfIndex(box.maxY);
            int z0 = halfIndex(box.minZ), z1 = halfIndex(box.maxZ);
            if ((x0 | x1 | y0 | y1 | z0 | z1) < 0) {
                return 255;
            }
            for (int x = x0; x < x1; x++) {
                for (int y = y0; y < y1; y++) {
                    for (int z = z0; z < z1; z++) {
                        mask |= 1 << (x * 4 + y * 2 + z);
                    }
                }
            }
        }
        return mask == 0 ? 255 : mask;
    }

    private static int halfIndex(double coordinate) {
        double doubled = coordinate * 2;
        int index = (int) Math.round(doubled);
        return index >= 0 && index <= 2 && Math.abs(doubled - index) < 1e-6 ? index : -1;
    }
}
