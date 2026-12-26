package com.en001.bulwark.shape;

import com.en001.bulwark.Bulwark;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;


public final class ShapeServer {
    public static final int COLLISION_TRIANGLES = 1200;
    public static final int SYNC_TRIANGLES = 6000;
    private static final int PLOT_CHECK_TICKS = 20;
    private static final int MEASURE_TICKS = 200;

    private int measureInterval() {
        int n = measure == null ? 0 : measure.count();
        return n > 80_000 ? MEASURE_TICKS * 6 : n > 20_000 ? MEASURE_TICKS * 3 : MEASURE_TICKS;
    }
    private static final double LAYER_GAP = 2.0;

    private String typeId = "";
    private double sizeScale = 1.0;
    public static final double MAX_GROUND_RADIUS = 64.0;
    private double groundMin = 0.0, groundMax = MAX_GROUND_RADIUS;

    public void setGroundLimits(double min, double max) {
        double lo = Double.isFinite(min) ? Math.max(0.0, min) : 0.0;
        double hi = Double.isFinite(max) ? Math.max(lo, max) : MAX_GROUND_RADIUS;
        if (lo != groundMin || hi != groundMax) {
            groundMin = lo;
            groundMax = hi;
            specKey = Long.MIN_VALUE;
        }
    }

    public double groundMax() {
        return groundMax;
    }
    private ShieldTypeDef def;
    private ShieldTypeDef.Perk perk;
    private double[] facing = {0, 0, 1};
    private Direction facingDir = Direction.SOUTH;

    public static final String DEFAULT_GROUND_TYPE = "create_bulwark:dome";
    public static final String DEFAULT_SHIP_TYPE = "create_bulwark:hull_skin";

    private ShapeSpec spec;
    private ShapeSpec fitted;
    private long specKey = Long.MIN_VALUE;
    private com.en001.bulwark.field.ShellMesh collisionShell;
    private AABB renderBounds;
    private double area = Double.NaN;
    private double[] renderTriangles;
    private int renderTriangleCount;
    private long version;

    private Measure measure;
    private long measureFp;
    private long plotKey = Long.MIN_VALUE;
    private long nextPlotCheck;
    private long nextMeasure;
    private boolean onShip;
    private double coverage = -1;
    private boolean outerSpent;
    private boolean failed;

    public void configure(String typeId, Direction facing) {
        configure(typeId, facing, 1.0);
    }

    public void configure(String typeId, Direction facing, double size) {
        configure(typeId, facing, size, "");
    }

    public void configure(String typeId, Direction facing, double size, String perkId) {
        String id = typeId == null ? "" : typeId;
        Direction f = facing == null ? Direction.SOUTH : facing;
        double sz = SizeRange.clamp(size);
        if (!id.equals(this.typeId) || f != facingDir || sz != sizeScale) {
            this.typeId = id;
            this.facingDir = f;
            this.sizeScale = sz;
            this.facing = new double[]{f.getStepX(), f.getStepY(), f.getStepZ()};
            specKey = Long.MIN_VALUE;
            failed = false;
        }
        perkId = perkId == null ? "" : perkId;
        this.perkId = perkId;
        resolveDef();
    }

    private String perkId = "";

    public String effectiveTypeId() {
        return typeInUse(typeId, onShip);
    }

    public static String typeInUse(String cardType, boolean onShip) {
        return cardType.isEmpty() ? (onShip ? DEFAULT_SHIP_TYPE : DEFAULT_GROUND_TYPE) : cardType;
    }

    private void resolveDef() {
        def = ShieldTypes.get(effectiveTypeId());
        setPerk(perkId);
    }

    public ShieldTypeDef def() {
        return def != null && def.kind(onShip) != null ? def : null;
    }

    public void setPerk(String perkId) {
        perk = def == null ? null : def.perk(perkId);
    }

    private ShieldTypeDef.Perk activePerk() {
        return def() == null ? null : perk;
    }

    public ShieldTypeDef.Perk perk() {
        return activePerk();
    }

    public boolean reflects() {
        ShieldTypeDef.Perk active = activePerk();
        return active != null && active.reflects();
    }

    public double resistFor(String damageType) {
        ShieldTypeDef type = def();
        if (type == null) {
            return 1.0;
        }
        return type.resistFor(damageType) * (perk == null ? 1.0 : perk.resistFor(damageType));
    }

    public boolean inactiveHere() {
        return def != null && def.kind(onShip) == null;
    }

    public String typeId() {
        return typeId;
    }

    public ShapeSpec spec() {
        return spec;
    }

    public ShapeSpec fitted() {
        return fitted;
    }

    public Measure measure() {
        return measure;
    }

    public boolean onShip() {
        return onShip;
    }

    public com.en001.bulwark.field.ShellMesh collisionShell() {
        return collisionShell;
    }

    public double area() {
        return area;
    }

    public AABB renderBounds() {
        return renderBounds;
    }

    public AABB worldRenderBounds(BlockPos pos) {
        if (renderBounds == null) {
            return null;
        }
        return com.en001.bulwark.field.ShipFrame.toWorld(lastLevel, pos, renderBounds.move(pos));
    }

    public double[] renderTriangles() {
        return renderTriangles;
    }

    public int renderTriangleCount() {
        return renderTriangleCount;
    }

    private ServerLevel lastLevel;

    public double coverage() {
        return coverage;
    }

    public long version() {
        return version;
    }

    public double sizeScale() {
        return sizeScale;
    }

    public Direction facing() {
        return facingDir;
    }

    public void setOuterSpent(boolean spent) {
        if (spent != outerSpent) {
            outerSpent = spent;
            specKey = Long.MIN_VALUE;
        }
    }

    public boolean outerSpent() {
        return outerSpent;
    }

    public void invalidate() {
        specKey = Long.MIN_VALUE;
        nextMeasure = Long.MIN_VALUE;
        nextPlotCheck = Long.MIN_VALUE;
        plotKey = Long.MIN_VALUE;
        failed = false;
    }

    public boolean update(BlockPos pos, ServerLevel level, ServerSubLevel sub, double radius, double clearance) {
        long now = level.getGameTime();
        lastLevel = level;
        boolean ship = sub != null;
        if (ship != onShip) {
            onShip = ship;
            specKey = Long.MIN_VALUE;
            resolveDef();
        }
        if (sub != null && clearance != lastSgDistance) {
            specKey = Long.MIN_VALUE;
        }
        lastSgRadius = radius;
        lastSgDistance = clearance;
        if (def() == null || failed) {
            clearShell();
            return false;
        }
        try {
            if (onShip && remeasure(level, sub, pos, now)) {
                specKey = Long.MIN_VALUE;
            }
            pollSkin();
            ShapeSpec target = target(radius, clearance);
            if (target.key() != specKey) {
                rebuild(target, pos);
            }
            return collisionShell != null && collisionShell.triangles() > 0 && area > 0;
        } catch (Throwable t) {
            failed = true;
            clearShell();
            Bulwark.LOG.error("[Bulwark] Shape for {} at {} failed; the field stays down until its settings change",
                    effectiveTypeId(), pos, t);
            return false;
        }
    }

    private void clearShell() {
        spec = null;
        fitted = null;
        collisionShell = null;
        area = Double.NaN;
        renderTriangles = null;
        renderTriangleCount = 0;
        coverage = -1;
    }

    private int[] offset = ShieldOffset.ZERO;

    public void setOffset(int[] o) {
        int[] v = o == null ? ShieldOffset.ZERO : new int[]{ShieldOffset.clamp(o[0]), ShieldOffset.clamp(o[1]), ShieldOffset.clamp(o[2])};
        if (!java.util.Arrays.equals(v, offset)) {
            offset = v;
            specKey = Long.MIN_VALUE;
        }
    }

    public int[] effectiveOffset() {
        ShapeKind kind = def == null ? null : onShip ? def.ship() : def.ground();
        return ShieldOffset.effective(offset, onShip, kind);
    }

    public String offsetLock() {
        ShapeKind kind = def == null ? null : onShip ? def.ship() : def.ground();
        return ShieldOffset.lockReason(onShip, kind);
    }

    private double lastSgRadius = Double.NaN, lastSgDistance = Double.NaN;

    public double areaAt(double size) {
        if (def == null || failed || !Double.isFinite(lastSgRadius)) {
            return Double.NaN;
        }
        ShapeKind kind = onShip ? def.ship() : def.ground();
        if (kind == null || kind == ShapeKind.HULL && onShip || (onShip && measure == null)) {
            return Double.NaN;
        }
        double keepSize = sizeScale;
        ShapeSpec keepFitted = fitted;
        try {
            sizeScale = SizeRange.clamp(size);
            return target(lastSgRadius, lastSgDistance).area();
        } catch (Throwable t) {
            return Double.NaN;
        } finally {
            sizeScale = keepSize;
            fitted = keepFitted;
        }
    }

    private double hullDistance(double sgDistance) {
        return hullDistance(sgDistance, def == null ? 0 : def.pad(), sizeScale);
    }

    static double hullDistance(double sgDistance, double typePad, double sizeScale) {
        double base = Math.max(0.25, Math.min(0.5, sgDistance * 0.125)) + typePad;
        return Math.max(0.25, base * (sizeScale < 1.0 ? sizeScale * sizeScale : sizeScale));
    }

    private double pad(double sgDistance) {
        return Math.max(1.0, sgDistance) + (def == null ? 0 : def.pad());
    }

    private boolean remeasure(ServerLevel level, ServerSubLevel sub, BlockPos pos, long now) {
        boolean due = measure == null || now >= nextMeasure;
        if (now >= nextPlotCheck) {
            nextPlotCheck = now + PLOT_CHECK_TICKS;
            long k = ShipMeasure.plotKey(sub);
            if (k != plotKey) {
                plotKey = k;
                due = true;
            }
        }
        if (!due) {
            return false;
        }
        nextMeasure = now + measureInterval();
        boolean glued = def != null && def.ship() == ShapeKind.HULL
                && com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.HULL_SKIN_GLUED);
        boolean partial = glued && com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.HULL_SKIN_PARTIAL_BLOCKS);
        boolean materials = glued && com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.HULL_SKIN_SKIP_APPENDAGES);
        Measure m = ShipMeasure.measure(level, sub, pos, partial, materials);
        long fp = m.fingerprint();
        if (measure != null && fp == measureFp) {
            return false;
        }
        measure = m;
        measureFp = fp;
        return true;
    }


    private ShapeSpec target(double sgRadius, double sgDistance) {
        ShapeKind kind = onShip ? def.ship() : def.ground();
        if (kind == ShapeKind.HULL && !onShip) {
            kind = ShapeKind.ROUNDED_BOX;
        }
        ShapeSpec s;
        double[] dir = def.aimVector(facing);
        if (def.maxRadius() > 0) {
            s = ShapeSpec.sphere(0.5, 0.5, 0.5, Math.max(1.0, Math.min(def.maxRadius(), sgRadius * sizeScale)));
        } else if (kind == ShapeKind.HULL && measure != null && measure.hasExactBlocks()
                && com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.HULL_SKIN_GLUED)) {
            s = ShapeSpec.hull();
        } else if (kind == ShapeKind.HULL) {
            s = ShapeFit.ship(ShapeKind.ROUNDED_BOX, measure, pad(sgDistance), dir, def.capAngle());
        } else if (onShip) {
            s = ShapeFit.ship(kind, measure, pad(sgDistance), dir, def.capAngle());
            if (sizeScale != 1.0) {
                s = s.scaled(sizeScale);
            }
        } else {
            s = ShapeFit.ground(kind, Math.max(groundMin, Math.min(groundMax, sgRadius * sizeScale)), dir, def.capAngle(), def.height());
        }
        if (!onShip) {
            int[] o = ShieldOffset.effective(offset, false, kind);
            s = s.translated(o[0], o[1], o[2]);
        }
        fitted = s;
        if (def.inner() > 0 && kind != ShapeKind.HULL && !outerSpent) {
            double size = Math.max(1.0, Math.max(s.ax(), Math.max(s.ay(), s.az())));
            double f = (size + LAYER_GAP) / size;
            s = s.scaled(f).withInner(1.0 / f);
        }
        return s;
    }

    private void rebuild(ShapeSpec s, BlockPos pos) {
        specKey = s.key();
        spec = s;
        if (s.kind() == ShapeKind.HULL) {
            Skin skin = gluedHull(pos);
            if (skin != null) {
                useSkin(skin);
            } else if (lastSkin != null) {
                useSkin(lastSkin);
            } else {
                version++;
                collisionShell = null;
                area = Double.NaN;
                renderTriangles = null;
                renderTriangleCount = 0;
            }
            return;
        }
        if (skinJob != null) {
            skinJob.cancel(false);
            skinJob = null;
        }
        clearLastGlued();
        version++;
        ShapeMesh collision = ShapeMesher.mesh(s, COLLISION_TRIANGLES, 1.0);
        double[] b = s.bounds();
        renderBounds = new AABB(b[0], b[1], b[2], b[3], b[4], b[5]);
        collisionShell = com.en001.bulwark.field.ShellMesh.of(collision);
        area = s.area();
        renderTriangles = null;
        renderTriangleCount = 0;
        coverage = onShip && measure != null && fitted != null ? measure.coverage(fitted) : -1;
    }

    private void useSkin(Skin skin) {
        if (skin != lastSkin || collisionShell == null) {
            version++;
        }
        gluedRender = skin.render();
        gluedCollision = skin.collision();
        double[] b = skin.render().bounds();
        renderBounds = new AABB(b[0], b[1], b[2], b[3], b[4], b[5]);
        collisionShell = com.en001.bulwark.field.ShellMesh.of(skin.collision().tris(), skin.collision().triangles());
        area = skin.collision().area();
        renderTriangles = skin.render().tris();
        renderTriangleCount = skin.render().triangles();
        coverage = skin.coverage();
        lastSkin = skin;
    }

    private record Skin(HullSkinMesher.Mesh render, HullSkinMesher.Mesh collision, double coverage) {
    }

    private HullSkinMesher.Mesh gluedRender, gluedCollision;

    public HullSkinMesher.Mesh gluedSkin() {
        return gluedRender;
    }

    private static final java.util.concurrent.ExecutorService SKIN_BUILDER = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Bulwark hull skin");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static final java.util.Map<Long, Skin> SKIN_CACHE = java.util.Collections.synchronizedMap(
            new java.util.LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<Long, Skin> eldest) {
                    return size() > 24;
                }
            });
    private java.util.concurrent.Future<Skin> skinJob;
    private long skinJobKey = Long.MIN_VALUE;
    private boolean skinTaken;
    private Skin lastSkin;

    private long skinKey() {
        long key = measureFp;
        key = key * 31 + Double.doubleToLongBits(com.en001.bulwark.BulwarkConfig.hullSkinRenderOffset());
        key = key * 31 + com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.HULL_SKIN_MAX_TRIANGLES);
        key = key * 31 + com.en001.bulwark.BulwarkConfig.get(
                com.en001.bulwark.BulwarkConfig.HULL_SKIN_MAX_COLLISION_TRIANGLES);
        key = key * 31 + com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.HULL_SKIN_SEAL_OPENINGS);
        key = key * 31 + (com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.HULL_SKIN_SKIP_APPENDAGES) ? 1 : 0);
        return key;
    }

    private void pollSkin() {
        if (skinJob != null && !skinTaken && skinJob.isDone()) {
            specKey = Long.MIN_VALUE;
        }
    }

    private Skin gluedHull(BlockPos pos) {
        long key = skinKey();
        if (skinJob == null || skinJobKey != key) {
            if (skinJob != null) {
                skinJob.cancel(false);
            }
            skinJobKey = key;
            skinTaken = false;
            Skin cached = SKIN_CACHE.get(key);
            if (cached != null) {
                com.en001.bulwark.core.FieldMetrics.inc("hull-skin:cached");
                skinJob = java.util.concurrent.CompletableFuture.completedFuture(cached);
                return gluedHull(pos);
            }
            int n = measure.count();
            int[] xs = new int[n], ys = new int[n], zs = new int[n];
            for (int i = 0; i < n; i++) {
                xs[i] = measure.x(i);
                ys[i] = measure.y(i);
                zs[i] = measure.z(i);
            }
            int maxR = Math.min(com.en001.bulwark.network.HullMeshPayload.MAX_TRIANGLES,
                    com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.HULL_SKIN_MAX_TRIANGLES));
            int maxC = com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.HULL_SKIN_MAX_COLLISION_TRIANGLES);
            double renderOffset = com.en001.bulwark.BulwarkConfig.hullSkinRenderOffset();
            byte[] partialBlocks = measure.halfBlocks();
            java.util.BitSet fittings = measure.fittings();
            java.util.BitSet clearance = measure.clearance();
            java.util.BitSet structure = measure.structure();
            boolean trace = com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.DEBUG_FIELD_STATE_TRACE);
            int seal = com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.HULL_SKIN_SEAL_OPENINGS);
            boolean skipAppendages = com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.HULL_SKIN_SKIP_APPENDAGES);
            skinJob = SKIN_BUILDER.submit(() -> {
                long t0 = System.nanoTime();
                int[] keep = skipAppendages ? HullAppendages.hull(xs, ys, zs, n, fittings, clearance, structure, 0, 0, 0) : null;
                int[] hx = keep == null ? xs : HullAppendages.pick(xs, keep);
                int[] hy = keep == null ? ys : HullAppendages.pick(ys, keep);
                int[] hz = keep == null ? zs : HullAppendages.pick(zs, keep);
                byte[] profiles = keep == null ? partialBlocks : HullAppendages.pick(partialBlocks, keep);
                int hn = keep == null ? n : keep.length;
                HullSkinMesher.Solid solid = HullSkinMesher.Solid.of(hx, hy, hz, hn);
                HullSkinMesher.Solid drawn = seal > 0 ? HullSkinMesher.Solid.of(hx, hy, hz, hn, seal) : null;
                if (drawn == null) {
                    drawn = solid;
                }
                HullSkinMesher.Mesh render = profiles == null ? null
                        : HullSkinMesher.partialBlockFaces(drawn, hx, hy, hz, hn, profiles, renderOffset, maxR);
                if (render == null) {
                    render = HullSkinMesher.blockFaces(drawn, renderOffset, maxR);
                }
                HullSkinMesher.Mesh collision = HullSkinMesher.blockFaces(solid, 0, maxC);
                if (render == null) {
                    render = HullSkinMesher.coarseBlockFaces(hx, hy, hz, hn, 2, renderOffset, maxR, seal);
                }
                if (collision == null) {
                    collision = HullSkinMesher.coarseBlockFaces(hx, hy, hz, hn, 2, 0, maxC);
                }
                com.en001.bulwark.core.FieldMetrics.inc("hull-skin:build");
                if ((render != null && render.step() > 0) || (collision != null && collision.step() > 0)) {
                    com.en001.bulwark.core.FieldMetrics.inc("hull-skin:coarse");
                }
                if (trace) {
                    Bulwark.LOG.info("[Bulwark state-trace] hull-skin core={} blocks={} wrapped={} render={}{} collision={}{} area={} ms={}",
                            pos.toShortString(), n, hn, render == null ? -1 : render.triangles(), render != null && render.step() > 0 ? " (coarse)" : "",
                            collision == null ? -1 : collision.triangles(), collision != null && collision.step() > 0 ? " (coarse)" : "",
                            collision == null ? "-" : String.format(java.util.Locale.ROOT, "%.0f", collision.area()),
                            String.format(java.util.Locale.ROOT, "%.1f", (System.nanoTime() - t0) / 1e6));
                }
                Skin built = render == null || collision == null ? null : new Skin(render, collision, (double) hn / n);
                if (built != null) {
                    SKIN_CACHE.put(key, built);
                }
                return built;
            });
            return null;
        }
        if (!skinJob.isDone()) {
            return null;
        }
        if (skinTaken && lastSkin != null) {
            return lastSkin;
        }
        skinTaken = true;
        try {
            return skinJob.get();
        } catch (Exception e) {
            Bulwark.LOG.warn("[Bulwark] Failed to build the Hull Skin at {}", pos.toShortString(), e);
            return null;
        }
    }

    private void clearLastGlued() {
        gluedRender = null;
        gluedCollision = null;
        lastSkin = null;
    }
}
