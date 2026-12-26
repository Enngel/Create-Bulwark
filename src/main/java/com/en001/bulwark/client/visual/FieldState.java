package com.en001.bulwark.client.visual;

import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldEventPayload;
import com.en001.bulwark.visual.Colors;
import com.en001.bulwark.visual.Easing;
import com.en001.bulwark.visual.Expr;
import com.en001.bulwark.visual.Keyframes;
import com.en001.bulwark.visual.VisualDefs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

public final class FieldState {
    public static final class Frame {
        public double opacity = 1, scale = 1, emissive = 1, sweep = 1, noise = 0;
        Map<String, Keyframes> tracks;
        private Map<String, Double> fromTracks = Map.of();
        private double blend = 1;
        double t;

        void reset() {
            opacity = 1;
            scale = 1;
            emissive = 1;
            sweep = 1;
            noise = 0;
            tracks = null;
            fromTracks = Map.of();
            blend = 1;
        }

        private double layer(int index, String id, String prop, double def) {
            if (tracks == null) {
                return mix(fromTracks.getOrDefault("layer:" + index + "." + prop, def), def, blend);
            }
            String key = "layer:" + index + "." + prop;
            Keyframes k = tracks.get(key);
            if (k == null) {
                key = "layer:" + id + "." + prop;
                k = tracks.get(key);
            }
            double target = k == null ? def : k.sample(t);
            return mix(fromTracks.getOrDefault(key, def), target, blend);
        }

        double layerOpacity(int index, String id) {
            return index < 0 ? 1 : layer(index, id, "opacity", 1);
        }

        double layerSpeed(int index, String id) {
            return index < 0 ? 1 : layer(index, id, "speed", 1);
        }

        double layerScale(int index, String id) {
            return index < 0 ? 1 : layer(index, id, "scale", 1);
        }

        FrameSnapshot snapshot() {
            Set<String> keys = new HashSet<>(fromTracks.keySet());
            if (tracks != null) {
                for (String key : tracks.keySet()) {
                    if (key.startsWith("layer:")) {
                        keys.add(key);
                    }
                }
            }
            Map<String, Double> values = new HashMap<>();
            for (String key : keys) {
                double target = tracks == null || tracks.get(key) == null ? 1 : tracks.get(key).sample(t);
                values.put(key, mix(fromTracks.getOrDefault(key, 1.0), target, blend));
            }
            return new FrameSnapshot(opacity, scale, emissive, sweep, noise, Map.copyOf(values));
        }

        void blendFrom(FrameSnapshot from, double amount) {
            opacity = mix(from.opacity(), opacity, amount);
            scale = mix(from.scale(), scale, amount);
            emissive = mix(from.emissive(), emissive, amount);
            sweep = mix(from.sweep(), sweep, amount);
            noise = mix(from.noise(), noise, amount);
            fromTracks = from.layers();
            blend = amount;
        }

        private static double mix(double from, double to, double amount) {
            return from + (to - from) * Math.max(0, Math.min(1, amount));
        }
    }

    FieldRenderer.FieldMesh mesh = new FieldRenderer.FieldMesh();
    final Frame frame = new Frame();
    final double[] vars = new double[Expr.VARIABLES.size()];
    double powerGlow = 1;
    double additiveGain = 1;
    final Matrix4f inv = new Matrix4f();
    final Vector3f cam = new Vector3f();
    float[] fres = new float[0];
    private final float[][] rimPow = {new float[0], new float[0]};
    private final double[] rimPowKey = {Double.NaN, Double.NaN};
    private final boolean[] rimPowRestricted = new boolean[2];
    private int rimPowNext;
    float[] rip = new float[0];
    float[] displacement = new float[0];
    float[] dent = new float[0];
    float[] camDist = new float[0];
    int[] ripCol = new int[0];
    float[] vAlpha = new float[0];
    double[] surfX = new double[0], surfY = new double[0], surfZ = new double[0], surfD = new double[0];
    private final FieldCull cull = new FieldCull();
    private byte[] outcode = new byte[0];
    private boolean culling;
    private boolean[] culledTriangles = new boolean[0], visibleCorners = new boolean[0];
    int[] visibleRepresentatives = new int[0];
    int visibleRepresentativeCount;
    float[] secA = new float[0];
    float[] secEdge = new float[0];
    boolean sectorsActive;
    int secEdgeLayer = -1;
    double secCx, secCy, secCz;
    int secFx, secFz = -1, secMask;
    int[] vSector = new int[0];
    boolean sectorStyles;
    int drawMask = 0x3F;
    int[] vColor = new int[0];

    FieldRenderer.FieldMesh ghost;
    double ghostStart;
    int ghostTicks;
    boolean ghostShatter;
    VisualDefs.IdentityDef ghostIdentity;
    VisualDefs.IdentityDef identity;
    FieldWorld world = FieldWorld.NONE;
    private String lastType;
    private boolean typeKnown;
    private int lastTypeFlags;
    private double revealStart = -1e9;
    double reveal = 1;
    private int lastBand = -1;
    private double agitation;
    private double agitationAt;
    private Vec3 pressurePoint;
    private double lastPressureHit;
    private double lastPressureEffect = Double.NEGATIVE_INFINITY;
    private double localPressure;
    private int pressureHits;
    boolean inside;
    private boolean outsideOnly;
    private boolean[] facingAway = new boolean[0];

    boolean hidden(int t) {
        return outsideOnly && facingAway[t];
    }

    double wear;
    float[] thin = new float[0];
    float[] ember = new float[0];
    boolean wearPatches;

    double perkLevel(double target, double now) {
        double dt = perkLevelAt < 0 ? 1.0e6 : Math.max(0, now - perkLevelAt);
        perkLevelAt = now;
        perkLevel += (target - perkLevel) * (1 - Math.exp(-dt / 5.0));
        return perkLevel;
    }

    private double perkLevel, perkLevelAt = -1;

    static final double WEAR_EVERY = 2;
    private FieldRenderer.FieldMesh wearMesh;
    private int wearLoads;
    private double wearAt, wearShown;

    void prepareWear(double integrityPct, double now, boolean reduced) {
        wear = shattering() ? 0 : FieldWear.amount(integrityPct);
        wearPatches = wear > 0 && mesh != null && mesh.count > 0 && !mesh.flatHull;
        if (!wearPatches) {
            return;
        }
        if (wearMesh == mesh && wearLoads == mesh.loads && Math.abs(now - wearAt) < WEAR_EVERY && Math.abs(wear - wearShown) < 0.01) {
            return;
        }
        wearMesh = mesh;
        wearLoads = mesh.loads;
        wearAt = now;
        wearShown = wear;
        int n = mesh.count * 3;
        if (thin.length < n) {
            thin = new float[n];
            ember = new float[n];
        }
        double size = FieldWear.patchSize(mesh.radius, mesh.maxLocalEdge);
        double drift = now * (reduced ? 0.004 : 0.012);
        int[] unique = mesh.topology.unique;
        for (int i = 0; i < mesh.topology.uniqueCount; i++) {
            int v = unique[i];
            double x = FieldWear.noise(mesh.px[v] / size, mesh.py[v] / size + drift, mesh.pz[v] / size);
            thin[v] = (float) FieldWear.thinning(x, wear);
            ember[v] = (float) FieldWear.ember(x, wear);
        }
    }

    void prepareSectors(com.en001.bulwark.network.CoreStatusPayload status) {
        sectorsActive = false;
        sectorStyles = false;
        drawMask = 0x3F;
        ward = status == null || status.report() == null || !status.report().ward().holding() ? null : status.report().ward();
        if (status == null || !status.hasSectors() && ward == null || mesh == null || mesh.count == 0) {
            return;
        }
        int n = mesh.count * 3;
        if (secA.length < n) {
            secA = new float[n];
            secEdge = new float[n];
        }
        double cx = 0.5, cy = 0.5, cz = 0.5;
        com.en001.bulwark.shape.ShapeSpec s = mesh.spec;
        if (s != null && s.kind() != com.en001.bulwark.shape.ShapeKind.HULL) {
            double[] b = s.bounds();
            cx = (b[0] + b[3]) / 2;
            cy = (b[1] + b[4]) / 2;
            cz = (b[2] + b[5]) / 2;
        }
        float[] fills = new float[com.en001.bulwark.core.SectorModel.COUNT];
        for (int i = 0; i < fills.length; i++) {
            fills[i] = status.sectorFill(i);
        }
        int[] fore = status.sectorFore();
        secCx = cx;
        secCy = cy;
        secCz = cz;
        secFx = fore[0];
        secFz = fore[1];
        secMask = status.sectorDownMask();
        if (status.hasSectorStyles()) {
            if (vSector.length < n) {
                vSector = new int[n];
            }
            for (int v = 0; v < n; v++) {
                vSector[v] = com.en001.bulwark.core.SectorModel.classify(mesh.px[v] - cx, mesh.py[v] - cy, mesh.pz[v] - cz, fore[0], fore[1]);
            }
            sectorStyles = true;
        }
        sectorsActive = SectorShade.compute(mesh.px, mesh.py, mesh.pz, n, cx, cy, cz, fore[0], fore[1], status.sectorDownMask(),
                fills, secA, secEdge);
        if (ward != null) {
            for (int v = 0; v < n; v++) {
                double dx = mesh.px[v] - ward.x(), dy = mesh.py[v] - ward.y(), dz = mesh.pz[v] - ward.z();
                double d = Math.sqrt(dx * dx + dy * dy + dz * dz) / ward.radius();
                secA[v] = d >= 1 ? 0 : (sectorsActive ? secA[v] : 1);
                secEdge[v] = d >= 1 ? 0 : (float) SectorShade.smooth(0.6, 0.95, d);
            }
            sectorsActive = true;
        }
    }

    private com.en001.bulwark.network.FieldReport.Ward ward;

    boolean openAt(double x, double y, double z) {
        return ward != null && ward.open(x, y, z) || SectorShade.openAt(x - secCx, y - secCy, z - secCz, secFx, secFz, secMask);
    }

    double openSector(double x, double y, double z) {
        return sectorsActive && openAt(x, y, z) ? 0 : 1;
    }

    final ApproachHighlight approach = new ApproachHighlight();
    final ImpactTraces impacts = new ImpactTraces();
    double maxIntegrity = 1;

    private CoreState lastState = null;
    private String oneShot;
    private double oneShotStart;
    private double stateStart;
    private double lastEventT = -1;
    private VisualDefs.StateTimeline lastTimeline;
    private ResourceLocation activeAnimation;
    private String activeTimelineName;
    private FrameSnapshot transitionFrom;
    private double transitionStart;
    private int transitionDuration;
    private final Random rnd = new Random();
    private String styleId = "";

    private static final int MAX = 64;
    private final float[] rx = new float[MAX], ry = new float[MAX], rz = new float[MAX],
            rRadius = new float[MAX], rSpeed = new float[MAX], rThick = new float[MAX], rDur = new float[MAX], rInt = new float[MAX];
    private final int[] rColor = new int[MAX];
    private final double[] rStart = new double[MAX], wStart = new double[MAXW], dStart = new double[MAXD], cStart = new double[MAXC];
    private final boolean[] rFlash = new boolean[MAX];
    private int rippleCount;

    private static final int MAXW = 6;
    private final int[] wCoord = new int[MAXW], wColor = new int[MAXW];
    private final float[] wDur = new float[MAXW], wWidth = new float[MAXW], wInt = new float[MAXW];
    private final boolean[] wReverse = new boolean[MAXW];
    private int waveCount;

    private static final int MAXD = 8;
    private final float[] dx = new float[MAXD], dy = new float[MAXD], dz = new float[MAXD],
            dDur = new float[MAXD], dRadius = new float[MAXD], dDepth = new float[MAXD];
    private int dentCount;

    private static final int MAXC = 16;
    private final float[] cx = new float[MAXC], cy = new float[MAXC], cz = new float[MAXC],
            cDur = new float[MAXC], cRadius = new float[MAXC], cInt = new float[MAXC];
    private final int[] cColor = new int[MAXC];
    private int decalCount;

    private int overrideColor = -1;
    private double overrideUntil;
    private double flashUntil;
    private double flashIntensity;
    private double particleTokens;
    private double hitRate, lastHitTime;
    private double lastTokenTime;
    private FieldSettings settings = FieldSettings.DEFAULTS;

    boolean shattering() {
        return "collapse".equals(oneShot);
    }

    boolean visible(boolean active) {
        return active || "collapse".equals(oneShot) || "shutdown".equals(oneShot) || lastState == CoreState.STANDBY;
    }

    int colorOverride(double now) {
        return now < overrideUntil ? overrideColor : -1;
    }

    double flash(double now) {
        if (now >= flashUntil || settings.reducedFlashing()) {
            return 1;
        }
        return 1 + flashIntensity * (flashUntil - now) / 10.0;
    }

    void beforeMeshUpdate(CoreStatusPayload status, VisualDefs.IdentityDef id, double now) {
        String type = status.shapeInUse();
        int flags = status.typeFlags();
        if (!typeKnown) {
            typeKnown = true;
            lastType = type;
            lastTypeFlags = flags;
            identity = id;
            return;
        }
        boolean typeChanged = !Objects.equals(type, lastType);
        boolean outerLost = (flags & CoreStatusPayload.TYPE_OUTER_SPENT) != 0 && (lastTypeFlags & CoreStatusPayload.TYPE_OUTER_SPENT) == 0
                && Objects.equals(type, lastType);
        lastTypeFlags = flags;
        if (!typeChanged && !outerLost) {
            identity = id;
            return;
        }
        impacts.clear();
        if (mesh.count > 0 && !shattering()) {
            ghost = mesh;
            ghostStart = now;
            ghostShatter = outerLost;
            ghostTicks = outerLost ? 16 : 14;
            ghostIdentity = identity;
            mesh = new FieldRenderer.FieldMesh();
        }
        lastType = type;
        identity = id;
        if (typeChanged) {
            startReveal(now);
        }
    }

    void startReveal(double now) {
        revealStart = now;
    }

    double revealProgress(double now) {
        VisualDefs.IdentityDef id = identity;
        int ticks = id == null || id.revealTicks() <= 0 ? 16 : id.revealTicks();
        double r = (now - revealStart) / ticks;
        if (r >= 1) {
            return 1;
        }
        return Easing.apply(id == null ? "ease_out_cubic" : id.revealEase(), Math.max(0, r));
    }

    double ghostProgress(double now) {
        return ghost == null ? 1 : Math.max(0, Math.min(1, (now - ghostStart) / Math.max(1, ghostTicks)));
    }

    void animate(FieldWorld world, CoreStatusPayload status, VisualRegistry.Resolved look, double now, FieldSettings set) {
        this.world = world;
        this.settings = set;
        this.styleId = look.style().id().toString();
        this.maxIntegrity = Math.max(1, status.maxIntegrity());
        if (ghost != null && now - ghostStart > ghostTicks) {
            ghost = null;
        }
        CoreState s = CoreState.byId(status.state());
        if (s != lastState) {
            onStateChange(lastState, s, now);
            lastState = s;
            stateStart = now;
        }
        int band = status.band();
        if (lastBand >= 0 && band > lastBand && band >= 2) {
            react(look, "overheat", "", status.temperature(), center(), new Vec3(0, 1, 0), now, 1);
        }
        lastBand = band;
        VisualDefs.AnimationDef anim = look.animation();
        VisualDefs.StateTimeline tl = null;
        String timelineName = null;
        double t = 0;
        if (oneShot != null) {
            timelineName = oneShot;
            tl = anim.state(oneShot);
            t = now - oneShotStart;
            if (tl == null || t > tl.duration()) {
                oneShot = null;
                tl = null;
                timelineName = null;
            }
        }
        if (tl == null) {
            timelineName = firstState(anim, loopNames(s));
            tl = timelineName == null ? null : anim.states().get(timelineName);
            t = now - stateStart;
            if (tl != null && tl.loop() && tl.duration() > 0) {
                long iter = (long) Math.floor(t / tl.duration());
                t = t - iter * tl.duration();
                if (tl.probability() < 1) {
                    Random r = new Random(iter * 31 + world.seed());
                    if (r.nextFloat() >= tl.probability() || set.reducedFlashing()) {
                        tl = null;
                    }
                }
            }
        }
        if (!anim.id().equals(activeAnimation) || !Objects.equals(activeTimelineName, timelineName)) {
            if (activeAnimation != null && !"collapse".equals(activeTimelineName) && !"collapse".equals(timelineName)) {
                transitionDuration = Math.max(0, anim.crossfade());
                transitionFrom = transitionDuration == 0 ? null : frame.snapshot();
                transitionStart = now;
            } else {
                transitionFrom = null;
            }
            activeAnimation = anim.id();
            activeTimelineName = timelineName;
        }
        frame.reset();
        if (tl != null) {
            frame.tracks = tl.tracks();
            frame.t = t;
            for (Map.Entry<String, Keyframes> e : tl.tracks().entrySet()) {
                double v = e.getValue().sample(t);
                switch (e.getKey()) {
                    case "opacity" -> frame.opacity = v;
                    case "scale" -> frame.scale = v;
                    case "emissive", "brightness" -> frame.emissive = v;
                    case "sweep" -> frame.sweep = v;
                    case "noise_amplitude", "distortion" -> frame.noise = v;
                    default -> {
                    }
                }
            }
            if (tl != lastTimeline || t < lastEventT) {
                lastEventT = -1;
                lastTimeline = tl;
            }
            for (VisualDefs.TimedEvent ev : tl.events()) {
                if (ev.at() > lastEventT && ev.at() <= t) {
                    fireTimed(ev, look, now);
                }
            }
            lastEventT = t;
        }
        if (transitionFrom != null) {
            double amount = Math.max(0, Math.min(1, (now - transitionStart) / transitionDuration));
            frame.blendFrom(transitionFrom, amount);
            if (amount >= 1) {
                transitionFrom = null;
            }
        }
        if (set.reducedFlashing() && !shattering()) {
            frame.emissive = 1 + (frame.emissive - 1) * 0.35;
        }
        reveal = shattering() ? 1 : revealProgress(now);
        if (reveal < 1) {
            frame.sweep = Math.min(frame.sweep, reveal);
            VisualDefs.IdentityDef id = identity;
            if (id != null && id.revealScale() != 1f) {
                frame.scale *= id.revealScale() + (1 - id.revealScale()) * reveal;
            }
        }
        double dt = Math.max(0, now - agitationAt);
        agitationAt = now;
        agitation *= Math.exp(-dt / 40.0);
        double pressure = Math.min(1, agitation);
        if (!shattering() && pressure > 0.01) {
            frame.noise += 0.025 * pressure;
            frame.emissive *= 1 + (set.reducedFlashing() ? 0.03 : 0.08) * pressure;
        }
        if (!shattering() && now < flickerUntil) {
            double k = set.reducedFlashing() ? 0.12 : 0.45;
            double n = Math.sin(now * 2.3) * Math.sin(now * 5.7 + 1.3) + 0.35 * Math.sin(now * 11.1);
            frame.opacity *= 1.0 - k * Math.max(0.0, Math.min(1.0, n));
        }
    }

    private static String firstState(VisualDefs.AnimationDef animation, String... names) {
        for (String name : names) {
            if (animation.states().containsKey(name)) {
                return name;
            }
        }
        return null;
    }

    private static final String[] STRAINED_LOOPS = {"strained", "idle"};
    private static final String[] CRITICAL_LOOPS = {"critical", "strained", "idle"};
    private static final String[] COLD_START_LOOPS = {"cold_start", "spool_up"};
    private static final String[] LOCKOUT_LOOPS = {"lockout"};
    private static final String[] STANDBY_LOOPS = {"standby"};
    private static final String[] IDLE_LOOPS = {"idle"};

    private static String[] loopNames(CoreState s) {
        return switch (s) {
            case STRAINED -> STRAINED_LOOPS;
            case CRITICAL -> CRITICAL_LOOPS;
            case COLD_START -> COLD_START_LOOPS;
            case LOCKOUT -> LOCKOUT_LOOPS;
            case STANDBY, OFFLINE -> STANDBY_LOOPS;
            default -> IDLE_LOOPS;
        };
    }

    private void onStateChange(CoreState from, CoreState to, double now) {
        if (from == null) {
            return;
        }
        if (to == CoreState.LOCKOUT) {
            oneShot = "collapse";
            oneShotStart = now;
        } else if (from.projecting() && !to.projecting()) {
            oneShot = "shutdown";
            oneShotStart = now;
        } else if (to.projecting() && to != CoreState.COLD_START && !from.projecting()) {
            oneShot = "spool_up";
            oneShotStart = now;
            startReveal(now);
        } else if (from == CoreState.COLD_START && to != CoreState.COLD_START && to.projecting()) {
            startReveal(now - (identity == null ? 16 : identity.revealTicks()) * 0.5);
        }
    }

    private void fireTimed(VisualDefs.TimedEvent ev, VisualRegistry.Resolved look, double now) {
        Vec3 at = ev.where().equals("surface_random") ? randomSurface() : center();
        if (ev.sound() != null) {
            world.sound(ev.sound(), styleId, at.x, at.y, at.z, ev.volume(), ev.pitch());
        }
        if (ev.particle() != null) {
            for (int i = 0; i < ev.count() && takeParticle(now); i++) {
                Vec3 q = ev.where().equals("surface_random") ? randomSurface() : at;
                world.particle(ev.particle(), q.x, q.y, q.z, (rnd.nextDouble() - 0.5) * 0.1, rnd.nextDouble() * 0.05, (rnd.nextDouble() - 0.5) * 0.1);
            }
        }
        if (ev.reaction() != null) {
            react(look, ev.reaction(), "", 0, center(), Vec3.ZERO, now, 1);
        }
    }

    Vec3 center() {
        return new Vec3(mesh.cx, mesh.cy, mesh.cz);
    }

    float[] rimPower(double power, boolean restricted) {
        for (int i = 0; i < 2; i++) {
            if (rimPowKey[i] == power && (restricted || !rimPowRestricted[i])) {
                return rimPow[i];
            }
        }
        int slot = rimPowNext;
        rimPowNext = 1 - rimPowNext;
        int n = mesh.count * 3;
        if (rimPow[slot].length < n) {
            rimPow[slot] = new float[n];
        }
        float[] out = rimPow[slot];
        if (restricted) {
            for (int i = 0; i < visibleRepresentativeCount; i++) {
                int v = visibleRepresentatives[i];
                out[v] = (float) FieldMath.pow(fres[v], power);
            }
        } else {
            int[] rep = mesh.topology.rep;
            for (int v = 0; v < n; v++) {
                int r = rep[v];
                out[v] = r == v ? (float) FieldMath.pow(fres[v], power) : out[r];
            }
        }
        rimPowKey[slot] = power;
        rimPowRestricted[slot] = restricted;
        return out;
    }

    boolean hasSurfaceReactions() {
        return rippleCount != 0 || waveCount != 0 || decalCount != 0;
    }

    void prepareVertices(Vector3f camLocal, double now, VisualDefs.PatternDef pattern) {
        rimPowKey[0] = Double.NaN;
        rimPowKey[1] = Double.NaN;
        camValid = true;
        int n = mesh.count * 3;
        if (fres.length < n) {
            fres = new float[n];
            rip = new float[n];
            displacement = new float[n];
            dent = new float[n];
            camDist = new float[n];
            ripCol = new int[n];
            vAlpha = new float[n];
            vColor = new int[n];
            secA = new float[n];
            secEdge = new float[n];
        }
        MeshTopology topo = mesh.topology;
        int[] unique = topo.unique;
        int points = topo.uniqueCount;
        for (int i = 0; i < points; i++) {
            int v = unique[i];
            double dxv = camLocal.x - mesh.px[v], dyv = camLocal.y - mesh.py[v], dzv = camLocal.z - mesh.pz[v];
            double l = Math.sqrt(dxv * dxv + dyv * dyv + dzv * dzv);
            double dot = l < 1e-6 ? 1 : Math.abs((dxv * mesh.vnx[v] + dyv * mesh.vny[v] + dzv * mesh.vnz[v]) / l);
            fres[v] = (float) (1 - dot);
            camDist[v] = (float) l;
            rip[v] = 0;
            displacement[v] = 0;
            dent[v] = 0;
            ripCol[v] = 0xFFFFFF;
        }
        int live = 0;
        double intensity = settings.effectIntensity();
        for (int i = 0; i < rippleCount; i++) {
            double age = now - rStart[i];
            if (age > rDur[i]) {
                continue;
            }
            copyRipple(i, live++);
        }
        rippleCount = live;
        marksOnPatches = mesh.analytic && mesh.maxLocalEdge > COARSE_EDGE && !shattering();
        for (int i = 0; i < rippleCount && !marksOnPatches; i++) {
            double age = now - rStart[i];
            if (age < 0) {
                continue;
            }
            double fade = FieldMath.fade(age / rDur[i]) * rInt[i] * intensity;
            double front = rSpeed[i] * age / 20.0;
            double maxR = rRadius[i];
            double widest = Math.max(rThick[i], 2.0 * mesh.maxLocalEdge);
            double reach = rFlash[i] ? Math.max(maxR, 1.25 * mesh.maxLocalEdge) : maxR + widest * 2;
            double maxDistanceSquared = reach * reach;
            for (int j = 0; j < points; j++) {
                int v = unique[j];
                double ddx = mesh.px[v] - rx[i], ddy = mesh.py[v] - ry[i], ddz = mesh.pz[v] - rz[i];
                double distanceSquared = ddx * ddx + ddy * ddy + ddz * ddz;
                if (distanceSquared > maxDistanceSquared) {
                    continue;
                }
                double d = Math.sqrt(distanceSquared);
                double edge = mesh.shortestEdge[v];
                double s;
                if (rFlash[i]) {
                    double radius = Math.max(0.05, Math.max(maxR, 1.25 * edge));
                    s = Math.max(0, 1 - d / radius) * fade * Math.min(1, Math.max(0.05, maxR) / radius);
                } else {
                    if (front > maxR + widest) {
                        continue;
                    }
                    double thick = FieldMath.band(rThick[i], edge, 0.75);
                    double band = (d - front) / thick;
                    s = Math.exp(-band * band) * fade * Math.sqrt(Math.max(0.05, rThick[i]) / thick)
                            * (1 - Math.min(1, d / (maxR + 0.001)) * 0.5);
                }
                if (s > 0.01) {
                    ripCol[v] = rip[v] < 0.01 ? rColor[i] : Colors.lerp(ripCol[v], rColor[i], s / (rip[v] + s));
                    rip[v] += (float) s;
                }
                if (!rFlash[i]) {
                    double thick = FieldMath.band(rThick[i], edge, 2.0);
                    double band = (d - front) / thick;
                    double env = Math.exp(-band * band) * fade * (1 - Math.min(1, d / (maxR + 0.001)) * 0.5);
                    if (env > 0.01) {
                        double amount = Math.cos(band * Math.PI) * env * Math.min(0.18, rThick[i] * 0.35);
                        displacement[v] = (float) Math.max(-0.2, Math.min(0.2, displacement[v] + amount));
                    }
                }
            }
        }
        applyWaves(now, intensity);
        applyDents(now, intensity);
        applyDecals(now, intensity);
        int[] rep = topo.rep;
        for (int v = 0; v < n; v++) {
            int r = rep[v];
            if (r != v) {
                fres[v] = fres[r];
                camDist[v] = camDist[r];
                rip[v] = rip[r];
                displacement[v] = displacement[r];
                dent[v] = dent[r];
                ripCol[v] = ripCol[r];
            }
        }
    }

    void prepareSurface(Matrix4f localToClip, double now) {
        prepareSurface(localToClip, now, false);
    }

    void prepareSurface(Matrix4f localToClip, double now, boolean hullOutsideOnly) {
        FieldRenderer.FieldMesh m = mesh;
        culling = false;
        outsideOnly = false;
        if (shattering()) {
            return;
        }
        outsideOnly = hullOutsideOnly && m.flatHull && m.outwardSign != 0 && m.count > 0;
        if (localToClip != null) {
            cull.set(localToClip);
        }
        int n = m.count * 3;
        if (surfD.length < n) {
            surfX = new double[n];
            surfY = new double[n];
            surfZ = new double[n];
            surfD = new double[n];
            outcode = new byte[n];
        }
        double scale = frame.scale, noise = frame.noise;
        MeshTopology topo = m.topology;
        boolean anyOutside = false;
        for (int i = 0; i < topo.uniqueCount; i++) {
            int v = topo.unique[i];
            double x = m.flatHull ? m.px[v] : m.pivotX + (m.px[v] - m.pivotX) * scale;
            double y = m.flatHull ? m.py[v] : m.pivotY + (m.py[v] - m.pivotY) * scale;
            double z = m.flatHull ? m.pz[v] : m.pivotZ + (m.pz[v] - m.pivotZ) * scale;
            double d = m.flatHull ? 0 : m.surfaceDisplacement(v, noise, now, displacement[v]) + dent[v];
            surfX[v] = x;
            surfY[v] = y;
            surfZ[v] = z;
            surfD[v] = d;
            if (localToClip != null) {
                outcode[v] = (byte) cull.outcode(x + m.vnx[v] * d, y + m.vny[v] * d, z + m.vnz[v] * d);
                anyOutside |= outcode[v] != 0;
            }
        }
        if (anyOutside || outsideOnly) {
            prepareVisibleRepresentatives(topo, m.count, anyOutside);
        }
    }

    private void prepareVisibleRepresentatives(MeshTopology topo, int triangles, boolean testFrustum) {
        if (culledTriangles.length < triangles) {
            culledTriangles = new boolean[triangles];
            visibleCorners = new boolean[triangles * 3];
        }
        if (outsideOnly && facingAway.length < triangles) {
            facingAway = new boolean[triangles];
        }
        Arrays.fill(visibleCorners, 0, triangles * 3, false);
        for (int t = 0; t < triangles; t++) {
            int a = topo.rep[t * 3], b = topo.rep[t * 3 + 1], c = topo.rep[t * 3 + 2];
            boolean outside = testFrustum && (outcode[a] & outcode[b] & outcode[c]) != 0;
            culledTriangles[t] = outside;
            if (outsideOnly) {
                facingAway[t] = mesh.facesCamera(t, cam.x, cam.y, cam.z) != (mesh.outwardSign > 0);
            }
            if (outside || hidden(t)) {
                culling = true;
            } else {
                visibleCorners[a] = visibleCorners[b] = visibleCorners[c] = true;
            }
        }
        if (culling) {
            if (visibleRepresentatives.length < topo.uniqueCount) {
                visibleRepresentatives = new int[topo.uniqueCount];
            }
            visibleRepresentativeCount = 0;
            for (int i = 0; i < topo.uniqueCount; i++) {
                int v = topo.unique[i];
                if (visibleCorners[v]) {
                    visibleRepresentatives[visibleRepresentativeCount++] = v;
                }
            }
        }
    }

    boolean cullsLayer(double inset) {
        return culling && Math.abs(inset) <= FieldCull.REACH - 0.5;
    }

    boolean culled(int t) {
        return culling && culledTriangles[t];
    }

    private void applyWaves(double now, double intensity) {
        int live = 0;
        for (int i = 0; i < waveCount; i++) {
            if (now - wStart[i] <= wDur[i]) {
                wCoord[live] = wCoord[i];
                wColor[live] = wColor[i];
                wStart[live] = wStart[i];
                wDur[live] = wDur[i];
                wWidth[live] = wWidth[i];
                wInt[live] = wInt[i];
                wReverse[live] = wReverse[i];
                live++;
            }
        }
        waveCount = live;
        float[][] c = mesh.coords.c;
        for (int i = 0; i < waveCount; i++) {
            double age = now - wStart[i];
            if (age < 0) {
                continue;
            }
            double p = age / wDur[i];
            double front = wReverse[i] ? 1 - p : p;
            double fade = (1 - p * p) * wInt[i] * intensity;
            float[] coord = c[wCoord[i]];
            boolean wrap = wCoord[i] == ShapeCoords.AZIMUTH;
            double inv = 1.0 / Math.max(0.01, wWidth[i]);
            for (int j = 0; j < mesh.topology.uniqueCount; j++) {
                int v = mesh.topology.unique[j];
                double d = Math.abs(coord[v] - front);
                if (wrap) {
                    d = Math.min(d, 1 - d);
                }
                double b = d * inv;
                if (b > 3) {
                    continue;
                }
                double s = Math.exp(-b * b) * fade;
                if (s > 0.01) {
                    ripCol[v] = rip[v] < 0.01 ? wColor[i] : Colors.lerp(ripCol[v], wColor[i], s / (rip[v] + s));
                    rip[v] += (float) s;
                }
            }
        }
    }

    private void applyDents(double now, double intensity) {
        int live = 0;
        for (int i = 0; i < dentCount; i++) {
            if (now - dStart[i] <= dDur[i]) {
                dx[live] = dx[i];
                dy[live] = dy[i];
                dz[live] = dz[i];
                dStart[live] = dStart[i];
                dDur[live] = dDur[i];
                dRadius[live] = dRadius[i];
                dDepth[live] = dDepth[i];
                live++;
            }
        }
        dentCount = live;
        for (int i = 0; i < dentCount; i++) {
            double t = (now - dStart[i]) / dDur[i];
            if (t < 0) {
                continue;
            }
            double env = dentEnvelope(t) * dDepth[i] * Math.min(1, intensity);
            double r = Math.max(dRadius[i], 4 * mesh.maxLocalEdge);
            double r2 = r * r * 4;
            for (int j = 0; j < mesh.topology.uniqueCount; j++) {
                int v = mesh.topology.unique[j];
                double ddx = mesh.px[v] - dx[i], ddy = mesh.py[v] - dy[i], ddz = mesh.pz[v] - dz[i];
                double d2 = ddx * ddx + ddy * ddy + ddz * ddz;
                if (d2 > r2) {
                    continue;
                }
                dent[v] -= (float) (env * Math.exp(-d2 / (r * r)));
            }
        }
    }

    static double dentEnvelope(double t) {
        if (t <= 0 || t >= 1) {
            return 0;
        }
        double attack = Math.min(1, t / 0.12);
        double attackShape = attack * attack * (3 - 2 * attack);
        return attackShape * Math.exp(-4.0 * t) * Math.cos(2 * Math.PI * 1.6 * Math.max(0, t - 0.06));
    }

    private void applyDecals(double now, double intensity) {
        int live = 0;
        for (int i = 0; i < decalCount; i++) {
            if (now - cStart[i] <= cDur[i]) {
                cx[live] = cx[i];
                cy[live] = cy[i];
                cz[live] = cz[i];
                cStart[live] = cStart[i];
                cDur[live] = cDur[i];
                cRadius[live] = cRadius[i];
                cInt[live] = cInt[i];
                cColor[live] = cColor[i];
                live++;
            }
        }
        decalCount = live;
        for (int i = 0; i < decalCount && !marksOnPatches; i++) {
            double life = (now - cStart[i]) / cDur[i];
            if (life < 0) {
                continue;
            }
            double fade = (1 - life) * (1 - life) * cInt[i] * intensity;
            double radius = Math.max(cRadius[i], 1.25 * mesh.maxLocalEdge);
            double r2 = radius * radius;
            for (int j = 0; j < mesh.topology.uniqueCount; j++) {
                int v = mesh.topology.unique[j];
                double ddx = mesh.px[v] - cx[i], ddy = mesh.py[v] - cy[i], ddz = mesh.pz[v] - cz[i];
                double d2 = ddx * ddx + ddy * ddy + ddz * ddz;
                if (d2 > r2) {
                    continue;
                }
                double s = (1 - Math.sqrt(d2) / radius) * fade;
                if (s > 0.01) {
                    ripCol[v] = rip[v] < 0.01 ? cColor[i] : Colors.lerp(ripCol[v], cColor[i], s / (rip[v] + s));
                    rip[v] += (float) s;
                }
            }
        }
    }

    private static final double COARSE_EDGE = 5;
    private boolean marksOnPatches;

    interface Mark {
        double strength(double distance);
    }

    interface MarkSink {
        void mark(double x, double y, double z, double radius, int color, Mark mark);
    }

    void marks(double now, MarkSink sink) {
        if (!marksOnPatches) {
            return;
        }
        double intensity = settings.effectIntensity();
        for (int i = 0; i < rippleCount; i++) {
            double age = now - rStart[i];
            if (age < 0) {
                continue;
            }
            double fade = FieldMath.fade(age / rDur[i]) * rInt[i] * intensity, radius = Math.max(0.3, rRadius[i]);
            if (rFlash[i]) {
                sink.mark(rx[i], ry[i], rz[i], radius, rColor[i], d -> Math.max(0, 1 - d / radius) * fade);
                continue;
            }
            double front = rSpeed[i] * age / 20.0, thick = Math.max(0.35, rThick[i]);
            if (front <= radius + 2 * thick) {
                sink.mark(rx[i], ry[i], rz[i], Math.min(radius, front) + 2 * thick, rColor[i], d -> {
                    double band = (d - front) / thick;
                    return Math.exp(-band * band) * fade * (1 - Math.min(1, d / radius) * 0.5);
                });
            }
        }
        for (int i = 0; i < decalCount; i++) {
            double life = (now - cStart[i]) / cDur[i];
            if (life >= 0) {
                double fade = (1 - life) * (1 - life) * cInt[i] * intensity, radius = Math.max(0.3, cRadius[i]);
                sink.mark(cx[i], cy[i], cz[i], radius, cColor[i], d -> Math.max(0, 1 - d / radius) * fade);
            }
        }
    }

    private void copyRipple(int from, int to) {
        if (from == to) {
            return;
        }
        rx[to] = rx[from];
        ry[to] = ry[from];
        rz[to] = rz[from];
        rStart[to] = rStart[from];
        rRadius[to] = rRadius[from];
        rSpeed[to] = rSpeed[from];
        rThick[to] = rThick[from];
        rDur[to] = rDur[from];
        rInt[to] = rInt[from];
        rColor[to] = rColor[from];
        rFlash[to] = rFlash[from];
    }

    private void addRipple(Vec3 p, double radius, double speed, double thick, double dur, int color, double intensity, boolean flash, double start) {
        int max = Math.min(MAX, settings.maxRipples());
        if (max <= 0) {
            return;
        }
        int i = rippleCount < max ? rippleCount++ : oldestRipple();
        rx[i] = (float) p.x;
        ry[i] = (float) p.y;
        rz[i] = (float) p.z;
        rStart[i] = start;
        rRadius[i] = (float) radius;
        rSpeed[i] = (float) speed;
        rThick[i] = (float) thick;
        rDur[i] = (float) Math.max(1, dur);
        rColor[i] = color;
        rInt[i] = (float) intensity;
        rFlash[i] = flash;
    }

    private int oldestRipple() {
        int o = 0;
        for (int i = 1; i < rippleCount; i++) {
            if (rStart[i] < rStart[o]) {
                o = i;
            }
        }
        return o;
    }

    private void addWave(int coord, double duration, double width, int color, double intensity, boolean reverse, double now) {
        int i = waveCount < MAXW ? waveCount++ : 0;
        wCoord[i] = coord;
        wStart[i] = now;
        wDur[i] = (float) Math.max(1, duration);
        wWidth[i] = (float) width;
        wColor[i] = color;
        wInt[i] = (float) intensity;
        wReverse[i] = reverse;
    }

    private void addDent(Vec3 p, double radius, double depth, double duration, double now) {
        int i = dentCount < MAXD ? dentCount++ : 0;
        dx[i] = (float) p.x;
        dy[i] = (float) p.y;
        dz[i] = (float) p.z;
        dStart[i] = now;
        dDur[i] = (float) Math.max(2, duration);
        dRadius[i] = (float) radius;
        dDepth[i] = (float) depth;
    }

    private void addDecal(Vec3 p, double radius, double duration, int color, double intensity, double now) {
        int i = decalCount < MAXC ? decalCount++ : oldestDecal();
        cx[i] = (float) p.x;
        cy[i] = (float) p.y;
        cz[i] = (float) p.z;
        cStart[i] = now;
        cDur[i] = (float) Math.max(1, duration);
        cRadius[i] = (float) radius;
        cColor[i] = color;
        cInt[i] = (float) intensity;
    }

    private int oldestDecal() {
        int o = 0;
        for (int i = 1; i < decalCount; i++) {
            if (cStart[i] < cStart[o]) {
                o = i;
            }
        }
        return o;
    }

    public void onEvent(FieldWorld world, CoreStatusPayload status, FieldEventPayload p, double now) {
        this.world = world;
        if (status != null) {
            this.maxIntegrity = Math.max(1, status.maxIntegrity());
        }
        VisualRegistry.Resolved look = VisualRegistry.INSTANCE.resolve(status == null ? "" : status.style());
        if (status != null) {
            identity = VisualRegistry.INSTANCE.identity(status.shapeInUse());
        }
        onEvent(look, p, now);
        if (status != null && p.event() == FieldEventPayload.HIT && !Float.isNaN(p.x())) {
            shapeAnswers(com.en001.bulwark.client.sound.ShapeVoice.of(status), p, now);
        }
    }

    private double lastBody = -1e9;

    private void shapeAnswers(com.en001.bulwark.client.sound.ShapeVoice voice, FieldEventPayload p, double now) {
        float volume = com.en001.bulwark.client.sound.ShapeVoice.bodyVolume(p.damageType(), p.damage() / maxIntegrity, now - lastBody);
        if (volume > 0) {
            lastBody = now;
            world.sound(voice.body(), styleId, p.x(), p.y(), p.z(), volume, 0.94f + rnd.nextFloat() * 0.12f);
        }
    }

    public void onEvent(VisualRegistry.Resolved look, FieldEventPayload p, double now) {
        this.styleId = look.style().id().toString();
        byte e = p.event();
        boolean atCentre = e == FieldEventPayload.COLLAPSE || e == FieldEventPayload.ONLINE || Float.isNaN(p.x());
        Vec3 at = atCentre ? center() : new Vec3(p.x(), p.y(), p.z());
        Vec3 normal = new Vec3(p.nx(), p.ny(), p.nz());
        String name = FieldEventPayload.name(e);
        double boost = 1;
        if (e == FieldEventPayload.HIT) {
            hitRate = hitRate * Math.exp(-Math.max(0, now - lastHitTime) / 20.0) + 1.0;
            lastHitTime = now;
            agitation += p.damage() / maxIntegrity * 6.0;
            if (p.weakZone() && identity != null) {
                boost = identity.weakFlare();
            }
        } else if (e == FieldEventPayload.LAYER_LOST) {
            lastLayerLost = now;
        } else if (e == FieldEventPayload.UNDERSPEED || e == FieldEventPayload.STARVING) {
            flickerUntil = now + (e == FieldEventPayload.STARVING ? 24 : 32);
        }
        react(look, name, p.damageType(), p.damage(), at, normal, now, boost, atCentre ? (byte) -1 : e);
        if (e == FieldEventPayload.DEFLECT) {
            com.en001.bulwark.core.FieldMetrics.inc("projectile:glance_fx");
        }
        if (e == FieldEventPayload.HIT && p.weakZone()) {
            react(look, "weak_zone_hit", p.damageType(), p.damage(), at, normal, now, boost);
        }
        if (e == FieldEventPayload.HIT && !atCentre && p.damage() > 0) {
            updatePressure(look, p, at, normal, now);
        } else if (e == FieldEventPayload.COLLAPSE || e == FieldEventPayload.ONLINE) {
            impacts.clear();
            pressurePoint = null;
            lastPressureEffect = Double.NEGATIVE_INFINITY;
        }
    }

    private void updatePressure(VisualRegistry.Resolved look, FieldEventPayload event, Vec3 at, Vec3 normal, double now) {
        double elapsed = now - lastPressureHit;
        if (pressurePoint == null || elapsed > 28 || pressurePoint.distanceToSqr(at) > 9) {
            pressurePoint = at;
            pressureHits = 0;
            localPressure = 0;
        }
        lastPressureHit = now;
        pressureHits = Math.min(pressureHits + 1, 10);
        localPressure = Math.min(1, localPressure * Math.exp(-Math.max(0, elapsed) / 32.0)
                + Math.min(0.2, event.damage() / maxIntegrity * 2));
        if (pressureHits >= 3 && localPressure >= 0.09 && now - lastPressureEffect >= 24) {
            lastPressureEffect = now;
            react(look, "sustained_pressure", event.damageType(), event.damage(), at, normal, now, Math.max(0.35, localPressure));
            com.en001.bulwark.core.FieldMetrics.inc("field:pressure_fx");
        }
    }

    double lastLayerLost = -1e9;
    double flickerUntil = -1e9;

    void react(VisualRegistry.Resolved look, String event, String type, double damage, Vec3 at, Vec3 normal, double now, double boost) {
        react(look, event, type, damage, at, normal, now, boost, (byte) -1);
    }

    private void react(VisualRegistry.Resolved look, String event, String type, double damage, Vec3 at, Vec3 normal,
                       double now, double boost, byte contact) {
        vars[Expr.var("strength")] = damage;
        vars[Expr.var("damage")] = damage;
        inside = cameraInside();
        boolean any = rules(look.reactions().rules(), event, type, damage, at, normal, now, boost, contact);
        VisualDefs.IdentityDef id = identity;
        if (id != null) {
            any |= rules(id.reactions(), event, type, damage, at, normal, now, boost, contact);
        }
        if (!any && contact == FieldEventPayload.REFLECT) {
            impacts.add(contact, at, normal, now, 4.1, 0xFFE6AD, settings);
        }
        if (!any && event.equals("leak")) {
            double intensity = settings.reducedFlashing() ? 0.42 : 0.8;
            addRipple(at, 1.2, 0.13, 0.26, 10, 0xFFAA55, intensity, false, now);
            impacts.add(contact, at, normal, now, 2.4, 0xFF992F, settings);
            com.en001.bulwark.core.FieldMetrics.inc("projectile:pass_ripple");
            if (takeParticle(now)) {
                world.particle("minecraft:electric_spark", at.x, at.y, at.z,
                        normal.x * 0.18, normal.y * 0.18, normal.z * 0.18);
            }
        }
    }

    private boolean rules(java.util.List<VisualDefs.RuleDef> rules, String event, String type, double damage, Vec3 at, Vec3 normal,
                          double now, double boost, byte contact) {
        boolean any = false;
        for (VisualDefs.RuleDef rule : rules) {
            if (!rule.on().equals(event)) {
                continue;
            }
            if (!rule.damageTypes().isEmpty() && !rule.damageTypes().contains(type)) {
                continue;
            }
            if (damage < rule.minStrength() || damage > rule.maxStrength()) {
                continue;
            }
            if (rule.insideFilter() != null && rule.insideFilter() != inside) {
                continue;
            }
            for (VisualDefs.EffectDef e : rule.effects()) {
                effect(e, at, normal, inside, now, boost, contact);
            }
            any = true;
            if (rule.exclusive()) {
                break;
            }
        }
        return any;
    }

    private void effect(VisualDefs.EffectDef e, Vec3 at, Vec3 normal, boolean inside, double now, double boost, byte contact) {
        boolean reduced = settings.reducedFlashing();
        double intensity = settings.effectIntensity();
        double rapid = rapidFireFactor(now);
        int color = Colors.parse(e.s("color", "#BEE9FF"), 0xBEE9FF);
        switch (e.type()) {
            case "ripple" -> {
                double radius = e.n("radius", 2, vars), delay = e.n("delay", 0, vars);
                double power = e.n("intensity", 1, vars) * boost;
                addRipple(at, radius, e.n("speed", 6, vars), e.n("thickness", 0.35, vars),
                        e.n("duration", 12, vars), color, power, false, now + delay);
                if (contact == FieldEventPayload.HIT && delay == 0 && power > 0) {
                    impacts.add(contact, at, normal, now, radius, color, settings);
                }
            }
            case "hex_flash", "cell_highlight", "heat_glow" -> {
                if (!reduced || e.type().equals("heat_glow")) {
                    addRipple(at, e.n("radius", 1.5, vars), 0, 1, e.n("duration", e.type().equals("heat_glow") ? e.n("decay", 40, vars) : 6, vars),
                            color, e.n("intensity", 1.2, vars) * boost, true, now);
                }
            }
            case "scorch" -> addDecal(at, e.n("radius", 1.2, vars), e.n("duration", 120, vars), color,
                    e.n("intensity", 0.6, vars) * boost, now);
            case "coord_wave" -> {
                double width = e.n("width", 0.08, vars);
                addWave(ShapeCoords.coord(e.s("coord", "height")), e.n("duration", 20, vars), reduced ? width * 1.5 : width, color,
                        e.n("intensity", 0.8, vars) * (reduced ? 0.6 : 1), e.n("reverse", 0, vars) > 0, now);
            }
            case "dent" -> addDent(at, e.n("radius", 2, vars), e.n("depth", 0.25, vars) * boost, e.n("duration", 16, vars), now);
            case "pepper" -> {
                if (!reduced) {
                    int count = (int) Math.round(e.n("count", 8, vars) * intensity);
                    double radius = e.n("radius", 1.5, vars);
                    for (int i = 0; i < count; i++) {
                        Vec3 q = at.add(tangent(normal, radius * Math.sqrt(rnd.nextDouble())));
                        addRipple(q, e.n("size", 0.35, vars), 0, 1, e.n("duration", 5, vars), color, e.n("intensity", 1, vars) * boost,
                                true, now + rnd.nextDouble() * 3);
                    }
                }
            }
            case "crawl" -> {
                int count = (int) Math.max(1, Math.round(e.n("count", 6, vars) * Math.max(0.5, intensity)));
                int sparks = (int) Math.max(1, Math.round(count * rapid));
                double step = e.n("length", 3, vars) / count;
                double dur = e.n("duration", 12, vars);
                Vec3 q = at;
                for (int i = 0; i < count; i++) {
                    q = q.add(tangent(normal, step));
                    if (!reduced) {
                        addRipple(q, e.n("size", 0.45, vars), 0, 1, 4, color, e.n("intensity", 1.1, vars) * boost, true, now + dur * i / count);
                    }
                    if (i < sparks && takeParticle(now)) {
                        world.particle("minecraft:electric_spark", q.x, q.y, q.z, normal.x * 0.05, normal.y * 0.05, normal.z * 0.05);
                    }
                }
            }
            case "streak" -> {
                int count = (int) Math.round(e.n("count", 10, vars) * intensity * rapid);
                double length = e.n("length", 4, vars);
                double speed = e.n("speed", 0.6, vars);
                if (count > 0 && (contact == FieldEventPayload.REFLECT || contact == FieldEventPayload.DEFLECT
                        || contact == FieldEventPayload.LEAK)) {
                    int tint = contact == FieldEventPayload.LEAK ? 0xFF730D :
                            contact == FieldEventPayload.REFLECT ? 0xFFE6AD : 0x5DCEFF;
                    impacts.add(contact, at, normal, now, length, tint, settings);
                }
                String particle = e.s("particle", "minecraft:end_rod");
                Vec3 d = normal.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : normal.normalize();
                for (int i = 0; i < count && takeParticle(now); i++) {
                    double s = length * i / Math.max(1, count - 1);
                    world.particle(particle, at.x + d.x * s, at.y + d.y * s, at.z + d.z * s, d.x * speed, d.y * speed, d.z * speed);
                }
            }
            case "particles", "spark_arcs" -> {
                String particle = e.type().equals("spark_arcs") ? "minecraft:electric_spark" : e.s("particle", "minecraft:electric_spark");
                int count = (int) Math.round(e.n("count", 8, vars) * intensity * rapid);
                double spread = e.n(e.type().equals("spark_arcs") ? "length" : "spread", 1, vars);
                for (int i = 0; i < count && takeParticle(now); i++) {
                    double vx = (rnd.nextDouble() - 0.5) * spread * 0.3 + normal.x * 0.05;
                    double vy = (rnd.nextDouble() - 0.5) * spread * 0.3 + normal.y * 0.05;
                    double vz = (rnd.nextDouble() - 0.5) * spread * 0.3 + normal.z * 0.05;
                    world.particle(particle, at.x, at.y, at.z, vx, vy, vz);
                }
            }
            case "sound" -> {
                double[] camL = cameraLocal();
                if (camL != null && (e.num().containsKey("min_distance") || e.num().containsKey("max_distance"))) {
                    double d = Math.sqrt((camL[0] - at.x) * (camL[0] - at.x) + (camL[1] - at.y) * (camL[1] - at.y) + (camL[2] - at.z) * (camL[2] - at.z));
                    if (d < e.n("min_distance", 0, vars) || d > e.n("max_distance", 1e9, vars)) {
                        break;
                    }
                }
                world.sound(e.s("sound", "@impact_light"), styleId, at.x, at.y, at.z,
                        (float) (e.range("volume", 1, rnd) * Math.min(1, intensity)), (float) e.range("pitch", 1, rnd));
            }
            case "camera_shake" -> {
                boolean insideOnly = e.n("inside_only", 1, vars) > 0;
                if ((!insideOnly || inside) && !reduced && settings.cameraShake()) {
                    world.cameraShake(e.n("intensity", 0.3, vars) * intensity, e.n("duration", 8, vars));
                }
            }
            case "color_override" -> {
                overrideColor = color;
                overrideUntil = now + e.n("duration", 10, vars);
            }
            case "light_flash" -> {
                if (!reduced) {
                    flashIntensity = e.n("intensity", 1.5, vars);
                    flashUntil = now + e.n("duration", 6, vars);
                }
            }
            case "shatter" -> {
                int count = (int) Math.round(e.n("fragments", 80, vars) * intensity);
                String particle = e.s("particle", "minecraft:end_rod");
                for (int i = 0; i < count && mesh.count > 0 && takeParticle(now); i++) {
                    int tri = rnd.nextInt(mesh.count);
                    world.particle(particle, mesh.px[tri * 3], mesh.py[tri * 3], mesh.pz[tri * 3],
                            mesh.nx[tri] * 0.12, mesh.ny[tri] * 0.12 - 0.02, mesh.nz[tri] * 0.12);
                }
            }
            default -> {
            }
        }
    }

    private Vec3 tangent(Vec3 n, double length) {
        Vec3 nn = n.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : n.normalize();
        Vec3 a = Math.abs(nn.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 u = nn.cross(a).normalize(), w = nn.cross(u);
        double ang = rnd.nextDouble() * Math.PI * 2;
        return u.scale(Math.cos(ang) * length).add(w.scale(Math.sin(ang) * length));
    }

    double rapidFireFactor(double now) {
        double rate = hitRate * Math.exp(-Math.max(0, now - lastHitTime) / 20.0);
        return 1.0 / Math.sqrt(Math.max(1.0, rate / 3.0));
    }

    private boolean takeParticle(double now) {
        double rate = settings.particlesPerSecond() / 20.0;
        particleTokens = Math.min(rate * 8, particleTokens + (now - lastTokenTime) * rate);
        lastTokenTime = now;
        if (particleTokens >= 1) {
            particleTokens -= 1;
            return true;
        }
        return false;
    }

    private Vec3 randomSurface() {
        if (mesh.count == 0) {
            return center();
        }
        int v = rnd.nextInt(mesh.count * 3);
        return new Vec3(mesh.px[v], mesh.py[v], mesh.pz[v]);
    }

    double[] cameraLocal() {
        return camValid ? new double[]{cam.x, cam.y, cam.z} : world.cameraLocal();
    }

    boolean camValid;

    private boolean cameraInside() {
        double[] c = cameraLocal();
        return c != null && mesh.count != 0 && !mesh.flatHull && mesh.contains(c[0], c[1], c[2]);
    }

    static final class VistaFeedGuard {
        static boolean inFeed() {
            return com.en001.bulwark.compat.vista.VistaCompat.inFeed();
        }
    }

    record FrameSnapshot(double opacity, double scale, double emissive, double sweep, double noise,
                         Map<String, Double> layers) {
    }
}
