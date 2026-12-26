package com.en001.bulwark.client.visual;

import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldEventPayload;
import com.en001.bulwark.shape.ShapeFit;
import com.en001.bulwark.shape.ShapeKind;
import com.en001.bulwark.shape.ShapeMesher;
import com.en001.bulwark.shape.ShapeSpec;
import com.en001.bulwark.shape.ShieldTypeDef;
import com.en001.bulwark.visual.VisualDefs;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.stream.Stream;

@EnabledIfSystemProperty(named = "bulwark.preview", matches = ".+")
class FieldPreview {
    static final String NS = "create_bulwark";
    static final List<String> STYLES = com.en001.bulwark.visual.StyleIds.BUILT_IN.stream()
            .map(id -> id.substring(NS.length() + 1)).toList();
    static final int BG_TOP = 0x8DB4E2, BG_BOTTOM = 0xCFE0F0, GRASS1 = 0x6E9A44, GRASS2 = 0x648E3E;
    static final int SS = 3;

    static final class Looks {
        final Map<ResourceLocation, VisualDefs.PatternDef> patterns = new HashMap<>();
        final Map<ResourceLocation, VisualDefs.AnimationDef> animations = new HashMap<>();
        final Map<ResourceLocation, VisualDefs.ReactionDef> reactions = new HashMap<>();
        final Map<ResourceLocation, VisualDefs.StyleDef> styles = new HashMap<>();
        final Map<ResourceLocation, VisualDefs.IdentityDef> identities = new HashMap<>();
        final VisualDefs.Problems problems = new VisualDefs.Problems();

        static Looks load(Path resources) throws IOException {
            Looks l = new Looks();
            Path assets = resources.resolve("assets");
            if (!Files.isDirectory(assets)) {
                return l;
            }
            try (Stream<Path> nss = Files.list(assets)) {
                for (Path ns : nss.toList()) {
                    String n = ns.getFileName().toString();
                    l.kind(ns, n, "identity", (id, o) -> l.identities.put(id, VisualDefs.identity(id, o, l.problems)));
                    l.kind(ns, n, "pattern", (id, o) -> l.patterns.put(id, VisualDefs.pattern(id, o, l.problems)));
                    l.kind(ns, n, "animation", (id, o) -> l.animations.put(id, VisualDefs.animation(id, o, l.problems)));
                    l.kind(ns, n, "reaction", (id, o) -> l.reactions.put(id, VisualDefs.reactions(id, o, l.problems)));
                    l.kind(ns, n, "style", (id, o) -> l.styles.put(id, VisualDefs.style(id, o, l.problems)));
                }
            }
            return l;
        }

        private void kind(Path ns, String n, String kind, java.util.function.BiConsumer<ResourceLocation, JsonObject> sink) throws IOException {
            Path dir = ns.resolve(NS).resolve(kind);
            if (!Files.isDirectory(dir)) {
                return;
            }
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path f : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                    String rel = dir.relativize(f).toString().replace('\\', '/');
                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath(n, rel.substring(0, rel.length() - 5));
                    problems.file("assets/" + n + "/" + NS + "/" + kind + "/" + rel);
                    try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                        sink.accept(id, JsonParser.parseReader(r).getAsJsonObject());
                    }
                }
            }
        }

        VisualRegistry.Resolved resolve(String styleId) {
            ResourceLocation id = styleId == null || styleId.isEmpty() ? null : ResourceLocation.tryParse(styleId);
            if (id == null || !styles.containsKey(id)) {
                id = VisualRegistry.FALLBACK;
            }
            VisualDefs.StyleDef s = styles.get(id);
            ResourceLocation pat = null, anim = null, rea = null;
            int guard = 0;
            for (VisualDefs.StyleDef cur = s; cur != null && guard++ < 8; cur = cur.parent() == null ? null : styles.get(cur.parent())) {
                if (pat == null) pat = cur.pattern();
                if (anim == null) anim = cur.animation();
                if (rea == null) rea = cur.reactions();
            }
            VisualDefs.PatternDef p = pat == null ? null : patterns.get(pat);
            VisualDefs.AnimationDef a = anim == null ? null : animations.get(anim);
            VisualDefs.ReactionDef r = rea == null ? null : reactions.get(rea);
            return new VisualRegistry.Resolved(s != null ? s : BuiltIn.STYLE, p != null ? p : BuiltIn.PATTERN,
                    a != null ? a : BuiltIn.ANIMATION, r != null ? r : BuiltIn.REACTIONS);
        }

        VisualDefs.IdentityDef identity(String typeId) {
            if (typeId == null || typeId.isEmpty()) {
                return identities.get(VisualRegistry.NO_TYPE_IDENTITY);
            }
            VisualDefs.IdentityDef d = identities.get(ResourceLocation.tryParse(typeId));
            return d != null ? d : identities.get(VisualRegistry.DEFAULT_IDENTITY);
        }
    }

    static Map<String, ShieldTypeDef> types(Path resources) throws IOException {
        Map<String, ShieldTypeDef> out = new TreeMap<>();
        Path dir = resources.resolve("data/" + NS + "/bulwark/shield_type");
        if (!Files.isDirectory(dir)) {
            return out;
        }
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String name = f.getFileName().toString().replace(".json", "");
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    out.put(NS + ":" + name, ShieldTypeDef.parse(NS + ":" + name, JsonParser.parseReader(r).getAsJsonObject()));
                }
            }
        }
        List<Map.Entry<String, ShieldTypeDef>> sorted = new ArrayList<>(out.entrySet());
        sorted.sort((a, b) -> Integer.compare(a.getValue().order(), b.getValue().order()));
        Map<String, ShieldTypeDef> ordered = new LinkedHashMap<>();
        for (var e : sorted) {
            ordered.put(e.getKey(), e.getValue());
        }
        return ordered;
    }

    static final double[] FACING = {1, 0, 0};

    static ShapeSpec groundSpec(ShieldTypeDef t, double radius) {
        if (t == null) {
            return null;
        }
        ShapeKind kind = t.ground();
        if (kind == null) {
            return null;
        }
        ShapeSpec s;
        if (t.maxRadius() > 0) {
            s = ShapeSpec.sphere(0.5, 0.5, 0.5, Math.max(1.0, Math.min(t.maxRadius(), radius)));
        } else {
            s = ShapeFit.ground(kind, radius, t.aimVector(FACING), t.capAngle(), t.height());
        }
        if (t.inner() > 0) {
            double size = Math.max(1.0, Math.max(s.ax(), Math.max(s.ay(), s.az())));
            double f = (size + 2.0) / size;
            s = s.scaled(f).withInner(1.0 / f);
        }
        return s;
    }

    static final class World implements FieldWorld {
        final List<double[]> particles = new ArrayList<>();
        final List<String> sounds = new ArrayList<>();
        double now;
        double[] cam;

        @Override
        public void particle(String id, double x, double y, double z, double vx, double vy, double vz) {
            int c = id.contains("smoke") ? 0x777777 : id.contains("crit") ? 0xFFF2B0 : id.contains("spark") ? 0xB8F4FF : 0xFFFFFF;
            particles.add(new double[]{x, y, z, vx, vy, vz, now, c});
        }

        @Override
        public void sound(String sound, String styleId, double x, double y, double z, float volume, float pitch) {
            sounds.add(String.format(Locale.ROOT, "%.0f %s (%s) vol %.2f", now, sound, styleId, volume));
        }

        @Override
        public void cameraShake(double intensity, double duration) {
        }

        @Override
        public double[] cameraLocal() {
            return cam;
        }

        double cliffX = Double.POSITIVE_INFINITY;

        @Override
        public boolean solid(double x, double y, double z) {
            return y < 0 && x < cliffX;
        }

        @Override
        public boolean onShip() {
            return false;
        }

        @Override
        public long seed() {
            return 12345;
        }
    }

    static final class Recorder implements FieldRenderer.Output {
        record Batch(VisualDefs.LayerDef layer, boolean additive, float[] v, int count) {
        }

        final List<Batch> batches = new ArrayList<>();
        private float[] cur = new float[9 * 1024];
        private int n;
        private VisualDefs.LayerDef layer;
        private boolean additive;
        static final Map<String, TexturePixels.Pixels> TEX = new HashMap<>();

        static TexturePixels.Pixels tex(VisualDefs.LayerDef l) {
            return TEX.computeIfAbsent(TexturePixels.key(l), k -> TexturePixels.generate(l));
        }

        @Override
        public float begin(VisualDefs.LayerDef l, boolean add) {
            flush();
            layer = l;
            additive = add;
            return tex(l).aspect();
        }

        @Override
        public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
            if ((n + 1) * 9 > cur.length) {
                cur = java.util.Arrays.copyOf(cur, cur.length * 2);
            }
            int o = n * 9;
            cur[o] = x;
            cur[o + 1] = y;
            cur[o + 2] = z;
            cur[o + 3] = r;
            cur[o + 4] = g;
            cur[o + 5] = b;
            cur[o + 6] = a;
            cur[o + 7] = u;
            cur[o + 8] = v;
            n++;
        }

        void flush() {
            if (layer != null && n > 0) {
                batches.add(new Batch(layer, additive, java.util.Arrays.copyOf(cur, n * 9), n));
            }
            n = 0;
            layer = null;
        }
    }

    static final class Sim {
        final Looks looks;
        final Map<String, ShieldTypeDef> types;
        final FieldState st = new FieldState();
        final World world = new World();
        FieldSettings settings = FieldSettings.DEFAULTS;
        String typeId = "";
        String style = "";
        double radius = 8;
        CoreState state = CoreState.OFFLINE;
        double integrity = 1;
        double temperature = 40;
        int band = 0;
        boolean outerSpent;
        boolean legacy;
        byte sectorDown;
        byte[] sectorFill = new byte[0];
        VisualRegistry.Resolved look;
        VisualDefs.IdentityDef identity;
        CoreStatusPayload status;
        double power = 1;
        private long version = 1;
        private ShapeSpec spec;

        Sim(Looks looks, Map<String, ShieldTypeDef> types) {
            this.looks = looks;
            this.types = types;
        }

        ShieldTypeDef def() {
            return types.get(typeId);
        }

        String effectiveStyle() {
            if (!style.isEmpty()) {
                return style;
            }
            ShieldTypeDef d = def();
            return d == null || d.style().isEmpty() ? "" : d.style().contains(":") ? d.style() : NS + ":" + d.style();
        }

        void rebuildStatus() {
            ShieldTypeDef d = def();
            ShapeSpec s = groundSpec(d, radius);
            if (s != null && d != null && d.inner() > 0 && outerSpent) {
                s = ShapeFit.ground(d.ground(), radius, d.aimVector(FACING), d.capAngle(), d.height());
            }
            spec = s;
            byte kind = s == null ? CoreStatusPayload.NO_SHAPE : (byte) s.kind().ordinal();
            byte weak = d == null || d.weakZone() == null || d.weakMul() <= 1 ? -1 : (byte) d.weakZone().ordinal();
            int tf = d == null ? 0 : (d.porous() ? CoreStatusPayload.TYPE_POROUS : 0)
                    | (d.layered() ? CoreStatusPayload.TYPE_LAYERED : 0) | (outerSpent ? CoreStatusPayload.TYPE_OUTER_SPENT : 0);
            double maxI = 1000;
            status = new CoreStatusPayload(BlockPos.ZERO, (byte) state.ordinal(), (float) (integrity * maxI), (float) maxI, 500f, 1000f, 0f,
                    (float) temperature, (byte) band, 0f, (byte) CoreStatusPayload.FLAG_POOL, (short) 4, (short) 0, effectiveStyle(), -1,
                    1f, 1f, 1f, legacy ? "" : typeId, kind, s == null ? new float[0] : s.toArray(), 1f, version, 1f, weak, (byte) tf, sectorDown, sectorFill,
                    (float) power, 0f, -1f, 1f);
            look = looks.resolve(effectiveStyle());
            identity = legacy ? null : looks.identity(typeId);
        }

        MeshData mesh() {
            if (spec != null) {
                return ShapeClient.toMeshData(ShapeMesher.mesh(spec, ShapeClient.RENDER_TRIANGLES, 0.35), version);
            }
            ShieldTypeDef d = def();
            if (d != null && d.ground() == null) {
                return hullLike(radius, version);
            }
            return sgLikeDome(radius, version);
        }

        void applyShape(double now) {
            version++;
            rebuildStatus();
            st.beforeMeshUpdate(status, identity, now);
            MeshData m = mesh();
            boolean base = spec == null;
            st.mesh.setShape(m, spec, status.weakZone(), false, base);
        }

        void event(byte type, String damageType, double damage, double[] at, double[] dir, boolean weak, double now) {
            FieldEventPayload p = new FieldEventPayload(BlockPos.ZERO, type, damageType, (float) damage,
                    at == null ? Float.NaN : (float) at[0], at == null ? Float.NaN : (float) at[1], at == null ? Float.NaN : (float) at[2],
                    (float) dir[0], (float) dir[1], (float) dir[2], weak ? FieldEventPayload.FLAG_WEAK_ZONE : 0);
            st.onEvent(look, p, now);
        }

        double[][] surface(double x, double y, double z) {
            FieldRenderer.FieldMesh m = st.mesh;
            double l = Math.sqrt(x * x + y * y + z * z);
            x /= l;
            y /= l;
            z /= l;
            double best = -2;
            int bi = 0;
            for (int v = 0; v < m.count * 3; v++) {
                double dx = m.px[v] - m.cx, dy = m.py[v] - m.cy, dz = m.pz[v] - m.cz;
                double dl = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double d = dl < 1e-6 ? -1 : (dx * x + dy * y + dz * z) / dl;
                if (d > best) {
                    best = d;
                    bi = v;
                }
            }
            return new double[][]{{m.px[bi], m.py[bi], m.pz[bi]}, {m.vnx[bi], m.vny[bi], m.vnz[bi]}};
        }

        void frame(PreviewRaster r, double[] eye, double[] target, double now, boolean scenery) {
            rebuildStatusKeepMesh();
            world.now = now;
            world.cam = eye;
            FieldSettings.force(settings);
            st.animate(world, status, look, now, settings);
            st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
            r.camera(eye, target, 70);
            r.clearSky(BG_TOP, BG_BOTTOM);
            if (scenery) {
                r.groundCliff = world.cliffX;
                r.ground(48, GRASS1, GRASS2);
                r.box(0, 0, 0, 1, 1, 1, 0xC9A13B, 0xA8812B);
                r.box(2, 0, -3, 5, 2.5, 0, 0x8F8F8F, 0x7A7A7A);
                r.box(-4, 0, 1, -3, 4, 2, 0x6B4F2F, 0x5A4127);
            }
            Recorder rec = new Recorder();
            boolean active = state.projecting() || state == CoreState.STANDBY;
            FieldRenderer.legacy = legacy;
            FieldRenderer.drawField(st, look, identity, status, now, settings, false, active, rec);
            FieldRenderer.legacy = false;
            rec.flush();
            for (Recorder.Batch b : rec.batches) {
                r.layer(b.v(), b.count(), b.additive(), Recorder.tex(b.layer()));
            }
            for (double[] p : world.particles) {
                double age = now - p[6];
                if (age < 0 || age > 14) {
                    continue;
                }
                double k = age * 0.9;
                r.particle(p[0] + p[3] * k, p[1] + p[4] * k - 0.002 * age * age, p[2] + p[5] * k, (int) p[7], 1.0);
            }
            world.particles.removeIf(p -> now - p[6] > 14);
        }

        private void rebuildStatusKeepMesh() {
            ShapeSpec keep = spec;
            rebuildStatus();
            spec = keep;
        }
    }

    static MeshData sgLikeDome(double r, long version) {
        int rings = 16, seg = 32;
        List<double[]> tris = new ArrayList<>();
        double cx = 0.5, cy = 0.5, cz = 0.5;
        for (int i = 0; i < rings; i++) {
            double t0 = Math.PI / 2 * i / rings, t1 = Math.PI / 2 * (i + 1) / rings;
            for (int j = 0; j < seg; j++) {
                double p0 = 2 * Math.PI * j / seg, p1 = 2 * Math.PI * (j + 1) / seg;
                double[] a = sph(cx, cy, cz, r, t0, p0), b = sph(cx, cy, cz, r, t0, p1), c = sph(cx, cy, cz, r, t1, p0), d = sph(cx, cy, cz, r, t1, p1);
                if (i == 0) {
                    tris.add(new double[]{a[0], a[1], a[2], d[0], d[1], d[2], c[0], c[1], c[2]});
                } else {
                    tris.add(new double[]{b[0], b[1], b[2], d[0], d[1], d[2], c[0], c[1], c[2]});
                    tris.add(new double[]{b[0], b[1], b[2], c[0], c[1], c[2], a[0], a[1], a[2]});
                }
            }
        }
        return fromTris(tris, cx, cy, cz, version);
    }

    private static double[] sph(double cx, double cy, double cz, double r, double fromApex, double az) {
        double q = 4096;
        return new double[]{Math.round((cx + r * Math.sin(fromApex) * Math.cos(az)) * q) / q, Math.round((cy + r * Math.cos(fromApex)) * q) / q,
                Math.round((cz + r * Math.sin(fromApex) * Math.sin(az)) * q) / q};
    }

    static MeshData hullLike(double r, long version) {
        ShapeSpec box = ShapeSpec.roundedBox(0.5, 2.0, 0.5, r * 0.9, 2.0, r * 0.45, 0.9);
        var m = ShapeMesher.mesh(box, 3000, 0.6);
        List<double[]> tris = new ArrayList<>();
        for (int t = 0; t < m.count(); t++) {
            int a = t * 3;
            tris.add(new double[]{m.px()[a], m.py()[a], m.pz()[a], m.px()[a + 1], m.py()[a + 1], m.pz()[a + 1], m.px()[a + 2], m.py()[a + 2], m.pz()[a + 2]});
        }
        return fromTris(tris, 0.5, 2.0, 0.5, version);
    }

    private static MeshData fromTris(List<double[]> tris, double cx, double cy, double cz, long version) {
        int n = tris.size();
        float[] px = new float[n * 3], py = new float[n * 3], pz = new float[n * 3], nx = new float[n], ny = new float[n], nz = new float[n];
        for (int t = 0; t < n; t++) {
            double[] q = tris.get(t);
            for (int k = 0; k < 3; k++) {
                px[t * 3 + k] = (float) q[k * 3];
                py[t * 3 + k] = (float) q[k * 3 + 1];
                pz[t * 3 + k] = (float) q[k * 3 + 2];
            }
            double ux = q[3] - q[0], uy = q[4] - q[1], uz = q[5] - q[2], vx = q[6] - q[0], vy = q[7] - q[1], vz = q[8] - q[2];
            double fx = uy * vz - uz * vy, fy = uz * vx - ux * vz, fz = ux * vy - uy * vx;
            double mx = (q[0] + q[3] + q[6]) / 3 - cx, my = (q[1] + q[4] + q[7]) / 3 - cy, mz = (q[2] + q[5] + q[8]) / 3 - cz;
            if (fx * mx + fy * my + fz * mz < 0) {
                fx = -fx;
                fy = -fy;
                fz = -fz;
                float t1 = px[t * 3 + 1], t2 = py[t * 3 + 1], t3 = pz[t * 3 + 1];
                px[t * 3 + 1] = px[t * 3 + 2];
                py[t * 3 + 1] = py[t * 3 + 2];
                pz[t * 3 + 1] = pz[t * 3 + 2];
                px[t * 3 + 2] = t1;
                py[t * 3 + 2] = t2;
                pz[t * 3 + 2] = t3;
            }
            double fl = Math.sqrt(fx * fx + fy * fy + fz * fz);
            nx[t] = (float) (fx / fl);
            ny[t] = (float) (fy / fl);
            nz[t] = (float) (fz / fl);
        }
        return FieldRenderer.FieldMesh.rawMesh(version, n, px, py, pz, nx, ny, nz);
    }

    static double[] orbit(double[] target, double distance, double azimuthDeg, double elevationDeg) {
        double az = Math.toRadians(azimuthDeg), el = Math.toRadians(elevationDeg);
        return new double[]{target[0] + distance * Math.cos(el) * Math.sin(az), target[1] + distance * Math.sin(el),
                target[2] + distance * Math.cos(el) * Math.cos(az)};
    }

    static double[] target(Sim s) {
        FieldRenderer.FieldMesh m = s.st.mesh;
        return new double[]{m.cx, Math.max(1.5, m.cy * 0.85), m.cz};
    }

    static double gameDistance(Sim s) {
        return Math.max(6, s.st.mesh.radius * 1.75 + 2.5);
    }

    static void save(BufferedImage img, Path file) throws IOException {
        Files.createDirectories(file.getParent());
        ImageIO.write(img, "png", file.toFile());
    }

    static BufferedImage sheet(List<String> rowLabels, List<String> colLabels, BufferedImage[][] cells, String title) {
        int cw = cells[0][0].getWidth(), ch = cells[0][0].getHeight();
        int left = 130, top = 44;
        BufferedImage out = new BufferedImage(left + cw * colLabels.size(), top + ch * rowLabels.size(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x1E2226));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        g.drawString(title, 8, 18);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        for (int c = 0; c < colLabels.size(); c++) {
            g.drawString(colLabels.get(c), left + c * cw + 4, top - 6);
        }
        for (int rr = 0; rr < rowLabels.size(); rr++) {
            g.drawString(rowLabels.get(rr), 6, top + rr * ch + ch / 2);
            for (int c = 0; c < colLabels.size(); c++) {
                if (cells[rr][c] != null) {
                    g.drawImage(cells[rr][c], left + c * cw, top + rr * ch, null);
                }
            }
        }
        g.dispose();
        return out;
    }

    Path out;
    Path res;
    Looks looks;
    Looks oldLooks;
    Map<String, ShieldTypeDef> types;
    List<String> wanted;

    boolean want(String scene) {
        return wanted.contains("all") || wanted.contains(scene);
    }

    @Test
    void render() throws IOException {
        out = Path.of(System.getProperty("bulwark.preview"));
        res = Path.of(System.getProperty("bulwark.preview.resources", "src/main/resources"));
        wanted = List.of(System.getProperty("bulwark.preview.scenes", "all").split(","));
        looks = Looks.load(res);
        types = types(res);
        String old = System.getProperty("bulwark.preview.old", "");
        oldLooks = old.isEmpty() || !Files.isDirectory(Path.of(old)) ? null : Looks.load(Path.of(old));
        Files.createDirectories(out);
        Files.writeString(out.resolve("problems.txt"), String.join("\n", looks.problems.list) + "\n");
        System.out.println("[preview] looks: " + looks.styles.size() + " styles, " + looks.identities.size() + " identities, "
                + types.size() + " types, " + looks.problems.list.size() + " problem(s)");
        if (want("contact")) {
            contactSheet("contact_types_styles", FieldSettings.DEFAULTS, false, false);
        }
        if (want("lowglow")) {
            contactSheet("contact_types_styles_lowglow", new FieldSettings(false, 1, 1, 48, 128, false, 12, 240, false, 0.35, 1.5), false, false);
        }
        if (want("before") && oldLooks != null) {
            contactSheet("before_contact_types_styles", FieldSettings.DEFAULTS, true, false);
        }
        if (want("readability")) {
            readability();
        }
        if (want("ground")) {
            ground();
        }
        if (want("styles4")) {
            styles4();
        }
        if (want("impacts")) {
            impacts();
        }
        if (want("power")) {
            power();
        }
        if (want("clips") || wanted.stream().anyMatch(w -> w.startsWith("clip:"))) {
            clips();
        }
        if (want("bench")) {
            bench();
        }
        if (want("sectors")) {
            sectorsScene();
            sectorsZoom();
        }
        if (want("hullcabin")) {
            hullCabin();
        }
    }

    void hullCabin() throws IOException {
        com.en001.bulwark.shape.ShipFixtures.Ship cabin = com.en001.bulwark.shape.ShipFixtures.cabin(1, 2);
        int[] seals = {0, 1, 1};
        boolean[] outsideOnly = {false, false, true};
        List<String> cols = List.of("tiers.6: no seal, both sides", "door sealed, both sides", "tiers.7: sealed, outside only");
        double[][] eyes = {{-1.5, 4.2, -5.5}, {3.5, 2.6, 5.4}};
        double[][] targets = {{3.5, 2.2, 1}, {3.5, 2.0, 0}};
        BufferedImage[][] cells = new BufferedImage[2][3];
        for (int c = 0; c < 3; c++) {
            Sim s = sim(NS + ":hull_skin", "", false);
            settle(s, 40);
            s.settings = new FieldSettings(false, 1.0, 1.0, 48, 128, false, 12, 240, true, 1.0, 1.5, true, 384, outsideOnly[c]);
            com.en001.bulwark.shape.HullSkinMesher.Mesh m = com.en001.bulwark.shape.ShipFixtures.glued(cabin, 0.004, 8192, seals[c]);
            s.st.mesh.setShape(HullSkinRenderBenchTest.clientMesh(m, 900 + c), null, s.status.weakZone(), true, true);
            for (int r = 0; r < 2; r++) {
                PreviewRaster ras = new PreviewRaster(224 * SS, 140 * SS);
                cabinFrame(s, ras, eyes[r], targets[r], 100 + r);
                cells[r][c] = ras.image(SS);
            }
        }
        save(sheet(List.of("outside", "inside, facing the door"), cols, cells,
                "Hull Skin on a cabin with a door (offline preview, vanilla blending)"), out.resolve("hull_cabin.png"));
        FieldSettings.force(FieldSettings.DEFAULTS);
    }

    private static void cabinFrame(Sim s, PreviewRaster r, double[] eye, double[] target, double now) {
        s.world.now = now;
        s.world.cam = eye;
        FieldSettings.force(s.settings);
        s.st.animate(s.world, s.status, s.look, now, s.settings);
        s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
        r.camera(eye, target, 70);
        r.clearSky(BG_TOP, BG_BOTTOM);
        r.ground(48, GRASS1, GRASS2);
        int top = 0xA0703F, side = 0x8A6036;
        double[][] walls = {{0, 0, 0, 7, 1, 7}, {0, 4, 0, 7, 5, 7}, {0, 1, 0, 1, 4, 7}, {6, 1, 0, 7, 4, 7}, {1, 1, 6, 6, 4, 7},
                {1, 1, 0, 3, 4, 1}, {4, 1, 0, 6, 4, 1}, {3, 3, 0, 4, 4, 1}};
        for (double[] w : walls) {
            r.box(w[0], w[1], w[2], w[3], w[4], w[5], top, side);
        }
        Recorder rec = new Recorder();
        FieldRenderer.drawField(s.st, s.look, s.identity, s.status, now, s.settings, false, true, rec);
        rec.flush();
        for (Recorder.Batch b : rec.batches) {
            r.layer(b.v(), b.count(), b.additive(), Recorder.tex(b.layer()));
        }
    }

    void sectorsScene() throws IOException {
        String[] rows = {"", NS + ":bubble", NS + ":capsule", NS + ":lattice_cage", NS + ":dome"};
        String[] cols = {"all full", "fore open", "port open, fore 30%", "fore + top open"};
        byte f = (byte) 255, t30 = (byte) 77, z = 0;
        byte[][] fills = {{f, f, f, f, f, f}, {z, f, f, f, f, f}, {t30, f, z, f, f, f}, {z, f, f, f, z, f}};
        int[] open = {0, 1, 1 << 2, 1 | (1 << 4)};
        BufferedImage[][] cells = new BufferedImage[rows.length][cols.length];
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < cols.length; c++) {
                Sim sm = sim(rows[r], "", false);
                sm.sectorDown = (byte) open[c];
                sm.sectorFill = fills[c].clone();
                settle(sm, 70);
                PreviewRaster ras = new PreviewRaster(224 * SS, 140 * SS);
                double[] tgt = target(sm);
                sm.frame(ras, orbit(tgt, gameDistance(sm), 215, 24), tgt, 70, true);
                cells[r][c] = ras.image(SS);
            }
        }
        List<String> rl = new ArrayList<>();
        for (String r : rows) {
            rl.add(label(r));
        }
        save(sheet(rl, List.of(cols), cells, "sectors (M5) — seen from the north-west, fore = north"), out.resolve("sectors.png"));
    }

    void sectorsZoom() throws IOException {
        String[] rows = {NS + ":bubble", ""};
        String[] cols = {"fore open, from the north-west", "fore open, from the north", "port open, from the west"};
        double[] az = {215, 180, 270};
        int[] open = {1, 1, 1 << 2};
        byte f = (byte) 255;
        BufferedImage[][] cells = new BufferedImage[rows.length][cols.length];
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < cols.length; c++) {
                Sim sm = sim(rows[r], "", false);
                sm.sectorDown = (byte) open[c];
                sm.sectorFill = new byte[]{f, f, f, f, f, f};
                sm.sectorFill[Integer.numberOfTrailingZeros(open[c])] = 0;
                settle(sm, 70);
                PreviewRaster ras = new PreviewRaster(448 * SS, 280 * SS);
                double[] tgt = target(sm);
                sm.frame(ras, orbit(tgt, gameDistance(sm) * 0.8, az[c], 18), tgt, 70, true);
                cells[r][c] = ras.image(SS);
            }
        }
        save(sheet(List.of("bubble", "(no type)"), List.of(cols), cells, "sectors (M5) — close look"), out.resolve("sectors_zoom.png"));
    }

    Sim sim(String type, String style, boolean legacy) {
        Sim s = RenderStreamHarness.seeded(new Sim(legacy ? oldLooks : looks, types));
        s.typeId = type;
        s.style = style;
        s.legacy = legacy;
        ShieldTypeDef d = types.get(type);
        s.radius = 8;
        s.state = CoreState.ONLINE;
        s.applyShape(0);
        return s;
    }

    static void settle(Sim s, double t) {
        s.state = CoreState.OFFLINE;
        s.frame(new PreviewRaster(8, 8), new double[]{30, 10, 30}, new double[]{0, 2, 0}, 0, false);
        s.state = CoreState.ONLINE;
        for (double now = 1; now < t; now += 2) {
            s.frame(new PreviewRaster(8, 8), new double[]{30, 10, 30}, new double[]{0, 2, 0}, now, false);
        }
    }

    List<String> typeRows() {
        List<String> rows = new ArrayList<>();
        rows.add("");
        rows.addAll(types.keySet());
        return rows;
    }

    static String label(String type) {
        return type.isEmpty() ? "(no type)" : type.substring(type.indexOf(':') + 1);
    }

    void contactSheet(String name, FieldSettings set, boolean legacy, boolean unused) throws IOException {
        List<String> rows = typeRows();
        List<String> cols = new ArrayList<>();
        cols.add("");
        for (String st : STYLES) {
            cols.add(NS + ":" + st);
        }
        cols.add("custom");
        BufferedImage[][] cells = new BufferedImage[rows.size()][cols.size()];
        for (int r = 0; r < rows.size(); r++) {
            for (int c = 0; c < cols.size(); c++) {
                String style = cols.get(c);
                Sim s = sim(rows.get(r), style.equals("custom") ? NS + ":kinetic_barrier" : style, legacy);
                s.settings = set;
                if (style.equals("custom")) {
                    s.style = NS + ":deflector_screen";
                }
                settle(s, 70);
                PreviewRaster ras = new PreviewRaster(224 * SS, 140 * SS);
                double[] tgt = target(s);
                s.frame(ras, orbit(tgt, gameDistance(s), 38, 22), tgt, 70, true);
                cells[r][c] = ras.image(SS);
            }
        }
        List<String> rl = new ArrayList<>();
        for (String r : rows) {
            rl.add(label(r));
        }
        List<String> cl = new ArrayList<>();
        for (String c : cols) {
            cl.add(c.isEmpty() ? "type default" : c.equals("custom") ? "custom look" : c.substring(c.indexOf(':') + 1));
        }
        save(sheet(rl, cl, cells, name + " — idle, gameplay distance (offline preview, vanilla blending, no shader pack)"),
                out.resolve(name + ".png"));
    }

    void ground() throws IOException {
        List<String> rows = List.of("", NS + ":dome", NS + ":bubble", NS + ":ring_barrier", NS + ":bastion_wall", NS + ":layered_shell");
        List<String> cols = List.of("close, looking down", "grazing", "game distance", "cliff edge (air at x > 3)",
                "cliff edge, close");
        BufferedImage[][] cells = new BufferedImage[rows.size()][cols.size()];
        for (int r = 0; r < rows.size(); r++) {
            for (int c = 0; c < cols.size(); c++) {
                Sim s = sim(rows.get(r), "", false);
                if (c >= 3) {
                    s.world.cliffX = 3;
                }
                settle(s, 70);
                FieldRenderer.FieldMesh m = s.st.mesh;
                double rr = 2;
                for (int v = 0; v < m.count * 3; v++) {
                    if (m.py[v] < m.minY + 0.5) {
                        rr = Math.max(rr, Math.hypot(m.px[v] - m.cx, m.pz[v] - m.cz));
                    }
                }
                double[] eye, look;
                switch (c) {
                    case 0 -> {
                        double k = (rr - 2.2) / rr / Math.sqrt(2);
                        eye = new double[]{m.cx + rr * k, 1.75, m.cz + rr * k};
                        look = new double[]{m.cx + rr * 0.74, 0, m.cz + rr * 0.74};
                    }
                    case 1 -> {
                        eye = new double[]{m.cx + rr * 1.6, 0.35, m.cz + rr * 0.3};
                        look = new double[]{m.cx, 0.6, m.cz};
                    }
                    case 2 -> {
                        double[] tgt = target(s);
                        eye = orbit(tgt, gameDistance(s), 38, 22);
                        look = tgt;
                    }
                    case 3 -> {
                        double[] tgt = target(s);
                        eye = orbit(tgt, gameDistance(s) * 0.9, 60, 30);
                        look = tgt;
                    }
                    default -> {
                        double dz = Math.sqrt(Math.max(0, rr * rr - (3 - m.cx) * (3 - m.cx)));
                        double[] p = {3, 0, m.cz + dz};
                        eye = new double[]{p[0] - 0.5, 3.2, p[2] + 3.5};
                        look = p;
                    }
                }
                PreviewRaster ras = new PreviewRaster(224 * SS, 140 * SS);
                s.frame(ras, eye, look, 70, true);
                cells[r][c] = ras.image(SS);
            }
        }
        List<String> rl = new ArrayList<>();
        for (String r : rows) {
            rl.add(label(r));
        }
        save(sheet(rl, cols, cells, "ground contact — type default style (offline preview, vanilla blending)"), out.resolve("ground.png"));
    }

    void power() throws IOException {
        List<String> rows = List.of("kinetic_barrier", "riveted_bulkhead", "deflector_screen", "glass_bubble");
        List<String> cols = List.of("power x0.5", "power x1", "power x2", "power x3", "x1 + shader glow");
        double[] powers = {0.5, 1, 2, 3, 1};
        BufferedImage[][] cells = new BufferedImage[rows.size()][cols.size()];
        try {
            for (int r = 0; r < rows.size(); r++) {
                for (int c = 0; c < cols.size(); c++) {
                    FieldStage.forceShaders(c == 4);
                    Sim s = sim(NS + ":dome", NS + ":" + rows.get(r), false);
                    s.power = powers[c];
                    s.rebuildStatus();
                    settle(s, 70);
                    double[] tgt = target(s);
                    PreviewRaster ras = new PreviewRaster(320 * SS, 220 * SS);
                    s.frame(ras, orbit(tgt, s.st.mesh.radius * 1.05 + 1.5, 38, 16), tgt, 70, true);
                    cells[r][c] = ras.image(SS);
                }
            }
        } finally {
            FieldStage.forceShaders(null);
        }
        save(sheet(rows, cols, cells, "Power and shader glow (offline preview, vanilla blending, no shader pack)"),
                out.resolve("power.png"));
    }

    void styles4() throws IOException {
        List<String> rows = List.of("deflector_screen", "kinetic_barrier", "glass_bubble", "riveted_bulkhead");
        List<String> cols = List.of("dome", "dome, hit +3 t", "dome, 35 % integrity", "bastion_wall", "ring_barrier",
                "lattice_cage", "dome close");
        BufferedImage[][] cells = new BufferedImage[rows.size()][cols.size()];
        for (int r = 0; r < rows.size(); r++) {
            for (int c = 0; c < cols.size(); c++) {
                String type = switch (c) {
                    case 3 -> NS + ":bastion_wall";
                    case 4 -> NS + ":ring_barrier";
                    case 5 -> NS + ":lattice_cage";
                    default -> NS + ":dome";
                };
                Sim s = sim(type, NS + ":" + rows.get(r), false);
                settle(s, 70);
                double now = 70;
                if (c == 1) {
                    double[][] p = s.surface(-0.6, 0.45, 0.5);
                    s.event(FieldEventPayload.HIT, K, 80, p[0], p[1], false, 70);
                    now = 73;
                }
                if (c == 2) {
                    s.state = CoreState.STRAINED;
                    s.integrity = 0.35;
                    for (double t = 70; t < 110; t += 2) {
                        s.frame(new PreviewRaster(8, 8), new double[]{30, 10, 30}, new double[]{0, 2, 0}, t, false);
                    }
                    now = 110;
                }
                double[] tgt = target(s);
                double[] eye = c == 6 ? orbit(tgt, s.st.mesh.radius * 1.15 + 1.5, 30, 14) : orbit(tgt, gameDistance(s), 38, 22);
                PreviewRaster ras = new PreviewRaster(224 * SS, 140 * SS);
                s.frame(ras, eye, tgt, now, true);
                cells[r][c] = ras.image(SS);
            }
        }
        save(sheet(rows, cols, cells, "Art directions (offline preview, vanilla blending, no shader pack)"), out.resolve("styles4.png"));
    }

    void impacts() throws IOException {
        List<String> rows = List.of("Direct hit", "Bubble / Rebound", "Glancing bounce", "Leak");
        List<String> cols = List.of("Surface only   +3 ticks", "Impact   +1 tick", "Travel   +3 ticks",
                "Fade   +7 ticks", "Reduced flashing   +3 ticks");
        byte[] kinds = {FieldEventPayload.HIT, FieldEventPayload.REFLECT, FieldEventPayload.DEFLECT, FieldEventPayload.LEAK};
        String[] types = {"dome", "bubble", "dome", "bubble"};
        double[][] axes = {null, {0.83, 0.32, 0.45}, {-0.97, 0.25, 0.12}, {0.83, -0.44, -0.46}};
        int[] ages = {3, 1, 3, 7, 3};
        BufferedImage[][] cells = new BufferedImage[rows.size()][cols.size()];
        for (int r = 0; r < rows.size(); r++) {
            for (int c = 0; c < cols.size(); c++) {
                Sim s = sim(NS + ":" + types[r], "", false);
                s.settings = new FieldSettings(c == 4, 1, 1, 48, 128, false, 12, 0, false, 1, 1.5);
                settle(s, 70);
                double[][] p = s.surface(r == 2 ? 0.12 : 0.56, 0.38, 1);
                s.event(kinds[r], K, 24, p[0], r == 0 ? p[1] : axes[r], false, 70);
                if (c == 0) {
                    s.st.impacts.clear();
                }
                double[] eye = {p[0][0] - 0.35, p[0][1] + 0.85, p[0][2] + (r == 0 || r == 3 ? 3.2 : 5.2)};
                PreviewRaster ras = new PreviewRaster(300 * SS, 184 * SS);
                s.frame(ras, eye, p[0], 70 + ages[c], true);
                cells[r][c] = ras.image(SS);
            }
        }
        save(sheet(rows, cols, cells, "Bulwark     /     Impact responses     /     Offline renderer, particle budget zero"),
                out.resolve("impacts.png"));
    }

    void readability() throws IOException {
        List<String> rows = typeRows();
        List<String> cols = List.of("far (thumb)", "game distance", "close", "inside", "reduced+0.5 strained");
        BufferedImage[][] cells = new BufferedImage[rows.size()][cols.size()];
        for (int r = 0; r < rows.size(); r++) {
            for (int c = 0; c < cols.size(); c++) {
                Sim s = sim(rows.get(r), "", false);
                if (c == 4) {
                    s.settings = new FieldSettings(true, 1, 0.5, 48, 128, false, 12, 240, false, 1, 1.5);
                }
                settle(s, 70);
                double[] tgt = target(s);
                double d = gameDistance(s);
                double[] eye = switch (c) {
                    case 0 -> orbit(tgt, d * 2.2, 38, 18);
                    case 1, 4 -> orbit(tgt, d, 38, 22);
                    case 2 -> orbit(tgt, s.st.mesh.radius * 1.25 + 1.5, 30, 12);
                    default -> new double[]{s.st.mesh.cx + 1.5, 1.7, s.st.mesh.cz + 1.2};
                };
                double[] look = c == 3 ? new double[]{s.st.mesh.cx - 4, 3.5, s.st.mesh.cz - 5} : tgt;
                if (c == 4) {
                    s.state = CoreState.STRAINED;
                    s.integrity = 0.35;
                    for (double now = 70; now < 110; now += 2) {
                        s.frame(new PreviewRaster(8, 8), eye, look, now, false);
                    }
                }
                PreviewRaster ras = new PreviewRaster((c == 0 ? 112 : 224) * SS, (c == 0 ? 70 : 140) * SS);
                s.frame(ras, eye, look, c == 4 ? 110 : 70, true);
                BufferedImage img = ras.image(SS);
                if (c == 0) {
                    BufferedImage big = new BufferedImage(224, 140, BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = big.createGraphics();
                    g.setColor(new Color(0x1E2226));
                    g.fillRect(0, 0, 224, 140);
                    g.drawImage(img, 56, 35, null);
                    g.dispose();
                    img = big;
                }
                cells[r][c] = img;
            }
        }
        List<String> rl = new ArrayList<>();
        for (String r : rows) {
            rl.add(label(r));
        }
        save(sheet(rl, cols, cells, "readability — type default style (far thumbnail shown at 1x)"), out.resolve("readability.png"));
    }

    interface Script {
        void at(Sim s, int tick);
    }

    void clip(String name, String type, String style, int ticks, int step, double distMul, double az, double el, Script script) throws IOException {
        if (!want("clips") && !want("clip:" + name)) {
            return;
        }
        Sim s = sim(type, style, false);
        settle(s, 60);
        Path dir = out.resolve("clips").resolve(name);
        Files.createDirectories(dir);
        int frame = 0;
        double[] tgt0 = target(s);
        double dist0 = gameDistance(s);
        boolean fixedCamera = name.startsWith("type_change");
        for (int t = 0; t <= ticks; t++) {
            script.at(s, t);
            double now = 60 + t;
            double[] tgt = fixedCamera ? tgt0 : target(s);
            double[] eye = orbit(tgt, (fixedCamera ? Math.max(dist0, 18) : gameDistance(s)) * distMul, az, el);
            if (t % step == 0) {
                PreviewRaster ras = new PreviewRaster(320 * 2, 200 * 2);
                s.frame(ras, eye, tgt, now, true);
                save(ras.image(2), dir.resolve(String.format(Locale.ROOT, "f%03d.png", frame++)));
            } else {
                s.frame(new PreviewRaster(8, 8), eye, tgt, now, false);
            }
        }
        if (!s.world.sounds.isEmpty()) {
            Files.writeString(dir.resolve("sounds.txt"), String.join("\n", s.world.sounds) + "\n");
        }
    }

    static final String K = NS + ":kinetic", EX = NS + ":explosive", PI = NS + ":piercing", TH = NS + ":thermal",
            EN = NS + ":energy", SH = NS + ":shrapnel";

    void hitAt(Sim s, String dt, double dmg, double x, double y, double z, boolean weak, double now) {
        double[][] p = s.surface(x, y, z);
        s.event(FieldEventPayload.HIT, dt, dmg, p[0], p[1], weak, now);
    }

    void clips() throws IOException {
        String dome = NS + ":dome";
        for (String type : typeRows()) {
            String n = "boot_" + label(type).replace("(no type)", "none");
            clip(n, type, "", 50, 2, 1.0, 38, 22, (s, t) -> {
                if (t == 0) {
                    s.state = CoreState.OFFLINE;
                }
                if (t == 4) {
                    s.state = CoreState.ONLINE;
                }
            });
        }
        String[][] dmg = {{K, "30"}, {EX, "160"}, {PI, "25"}, {TH, "40"}, {EN, "60"}, {SH, "35"}};
        for (String[] d : dmg) {
            clip("damage_" + d[0].substring(d[0].indexOf(':') + 1), dome, "", 40, 1, 0.75, 20, 14,
                    (s, t) -> {
                        if (t == 2) {
                            hitAt(s, d[0], Double.parseDouble(d[1]), 0.6, 0.45, 1, false, 60 + t);
                        }
                    });
        }
        clip("pressure_kinetic", dome, NS + ":kinetic_barrier", 70, 2, 0.8, 24, 16, (s, t) -> {
            if (t >= 4 && t <= 20 && (t - 4) % 4 == 0) {
                hitAt(s, K, 30, 0.6, 0.35, 1, false, 60 + t);
            }
        });
        clip("overheat_and_recovery", dome, NS + ":kinetic_barrier", 100, 2, 0.95, 24, 16, (s, t) -> {
            if (t == 5) {
                s.state = CoreState.STRAINED;
                s.band = 2;
                s.temperature = 99;
                s.integrity = 0.6;
            }
            if (t == 30) {
                s.state = CoreState.CRITICAL;
                s.band = 3;
                s.temperature = 125;
                s.integrity = 0.22;
            }
            if (t == 60) {
                s.state = CoreState.STRAINED;
                s.temperature = 73;
                s.band = 1;
                s.integrity = 0.55;
                s.event(FieldEventPayload.RECHARGE_START, "", 0.55, null, new double[]{0, 1, 0}, false, 60 + t);
            }
            if (t == 85) {
                s.state = CoreState.ONLINE;
                s.temperature = 52;
                s.band = 0;
                s.integrity = 0.85;
            }
        });
        clip("lance_rim_hit", NS + ":lance", "", 36, 1, 0.8, 70, 12, (s, t) -> {
            if (t == 2) {
                hitAt(s, K, 40, 0.0, 0.75, 1, false, 60 + t);
            }
            if (t == 16) {
                hitAt(s, K, 40, 0.15, 0.2, 1, true, 60 + t);
            }
        });
        clip("umbrella_open_regen", NS + ":aegis_umbrella", "", 70, 2, 0.9, 30, 25, (s, t) -> {
            if (t == 0) {
                s.state = CoreState.OFFLINE;
            }
            if (t == 4) {
                s.state = CoreState.ONLINE;
            }
            if (t == 40) {
                s.integrity = 0.6;
                s.event(FieldEventPayload.RECHARGE_START, "", 0.6, null, new double[]{0, 1, 0}, false, 60 + t);
            }
        });
        clip("wall_impact_edge", NS + ":bastion_wall", "", 40, 1, 0.8, 60, 15, (s, t) -> {
            if (t == 2) {
                hitAt(s, EX, 140, 1, 0.3, 0, false, 60 + t);
            }
            if (t == 20) {
                hitAt(s, K, 40, 1, 0.1, -0.9, true, 60 + t);
            }
        });
        clip("capsule_end_hit", NS + ":capsule", "", 30, 1, 0.8, 50, 18, (s, t) -> {
            if (t == 2) {
                hitAt(s, K, 45, 1, 0.1, 0.05, true, 60 + t);
            }
        });
        clip("layered_layer_lost", NS + ":layered_shell", "", 40, 1, 0.9, 38, 20, (s, t) -> {
            if (t == 4) {
                double[][] p = s.surface(0.4, 0.5, 1);
                s.event(FieldEventPayload.LAYER_LOST, EX, 400, p[0], p[1], false, 60 + t);
                s.outerSpent = true;
                s.applyShape(60 + t);
                s.integrity = 0.3;
            }
        });
        clip("mirror_reflect", NS + ":mirror_shell", "", 40, 1, 0.8, 38, 15, (s, t) -> {
            if (t == 3) {
                double[][] p = s.surface(0.3, 0.3, 1);
                s.event(FieldEventPayload.HIT, K, 30, p[0], p[1], false, 60 + t);
                s.event(FieldEventPayload.REFLECT, K, 30, p[0], new double[]{0.25, 0.35, 0.9}, false, 60 + t);
            }
        });
        clip("cage_corner_hit", NS + ":lattice_cage", "", 36, 1, 0.8, 45, 20, (s, t) -> {
            if (t == 2) {
                hitAt(s, K, 40, 0, 0.2, 1, false, 60 + t);
            }
            if (t == 16) {
                hitAt(s, K, 40, 1, 0.8, 1, true, 60 + t);
            }
        });
        clip("meshnet_leak_vs_blocked", NS + ":mesh_net", "", 44, 1, 0.8, 38, 18, (s, t) -> {
            if (t == 2) {
                double[][] p = s.surface(0.2, 0.5, 1);
                s.event(FieldEventPayload.LEAK, K, 6, p[0], new double[]{-p[1][0], -p[1][1], -p[1][2]}, false, 60 + t);
            }
            if (t == 20) {
                hitAt(s, EX, 160, -0.3, 0.5, 1, false, 60 + t);
            }
        });
        clip("point_snap_regen", NS + ":point_bulwark", "", 50, 1, 1.0, 38, 22, (s, t) -> {
            if (t == 0) {
                s.state = CoreState.OFFLINE;
            }
            if (t == 3) {
                s.state = CoreState.ONLINE;
            }
            if (t == 24) {
                hitAt(s, K, 120, 1, 0.3, 0.3, false, 60 + t);
                s.integrity = 0.5;
            }
            if (t == 30) {
                s.event(FieldEventPayload.RECHARGE_START, "", 0.5, null, new double[]{0, 1, 0}, false, 60 + t);
            }
            if (t == 46) {
                s.integrity = 1;
                s.event(FieldEventPayload.RECHARGE_FULL, "", 1, null, new double[]{0, 1, 0}, false, 60 + t);
            }
        });
        clip("dome_strain_critical", dome, "", 90, 2, 1.0, 38, 22, (s, t) -> {
            if (t == 0) {
                s.state = CoreState.STRAINED;
                s.integrity = 0.4;
            }
            if (t == 40) {
                s.state = CoreState.CRITICAL;
                s.integrity = 0.18;
            }
            if (t % 6 == 0 && t < 40) {
                hitAt(s, K, 30, Math.sin(t) * 0.8, 0.5, Math.cos(t), false, 60 + t);
            }
        });
        clip("dome_overheat", dome, "", 60, 2, 1.0, 38, 22, (s, t) -> {
            s.temperature = 60 + t * 1.7;
            s.band = s.temperature > 150 ? 4 : s.temperature > 120 ? 3 : s.temperature > 90 ? 2 : s.temperature > 60 ? 1 : 0;
        });
        clip("type_change_dome_to_lance", dome, "", 40, 1, 1.0, 50, 20, (s, t) -> {
            if (t == 4) {
                s.typeId = NS + ":lance";
                s.applyShape(60 + t);
            }
        });
        clip("type_change_bubble_to_cage", NS + ":bubble", NS + ":deflector_screen", 40, 1, 1.0, 38, 20, (s, t) -> {
            if (t == 4) {
                s.typeId = NS + ":lattice_cage";
                s.applyShape(60 + t);
            }
        });
        clip("collapse_dome", dome, "", 30, 1, 1.0, 38, 22, (s, t) -> {
            if (t == 2) {
                s.state = CoreState.LOCKOUT;
                s.event(FieldEventPayload.COLLAPSE, "depleted", 0, null, new double[]{0, 1, 0}, false, 60 + t);
            }
        });
        clip("ring_idle", NS + ":ring_barrier", "", 60, 2, 1.0, 38, 22, (s, t) -> {
        });
        for (String art : STYLES) {
            clip("style_" + art, dome, NS + ":" + art, 60, 2, 1.0, 38, 22, (s, t) -> {
                if (t == 0) {
                    s.state = CoreState.OFFLINE;
                }
                if (t == 4) {
                    s.state = CoreState.ONLINE;
                }
                if (t == 40) {
                    hitAt(s, K, 70, 0.5, 0.5, 1, false, 60 + t);
                }
            });
        }
        clip("hull_idle", NS + ":hull_skin", "", 40, 2, 1.0, 38, 22, (s, t) -> {
        });
    }

    void bench() throws IOException {
        FieldRenderer.Output nul = new FieldRenderer.Output() {
            @Override
            public float begin(VisualDefs.LayerDef layer, boolean additive) {
                return 1;
            }

            @Override
            public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
            }
        };
        List<String> rows = typeRows();
        List<Sim> sims = new ArrayList<>();
        for (String type : rows) {
            Sim s = sim(type, "", false);
            settle(s, 60);
            sims.add(s);
        }
        double[][] results = new double[rows.size()][4];
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < sims.size(); k++) {
                Sim s = sims.get(k);
                for (int d = 0; d < 2; d++) {
                    double[] tgt = target(s);
                    double dist = d == 0 ? 46 : s.st.mesh.radius + 2;
                    double[] eye = orbit(tgt, dist, 38, d == 0 ? 18 : 8);
                    s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
                    int n = pass == 0 ? 300 : 600;
                    long t0 = System.nanoTime();
                    for (int i = 0; i < n; i++) {
                        double now = 1000 + pass * 2000 + d * 700 + i;
                        s.st.animate(s.world, s.status, s.look, now, s.settings);
                        FieldRenderer.drawField(s.st, s.look, s.identity, s.status, now, s.settings, false, true, nul);
                    }
                    if (pass == 1) {
                        results[k][d * 2] = (System.nanoTime() - t0) / 1e6 / n;
                        results[k][d * 2 + 1] = s.st.mesh.count;
                    }
                }
            }
        }
        StringBuilder sb = new StringBuilder("type                         46 blocks              2 blocks from the shell\n");
        for (int k = 0; k < rows.size(); k++) {
            sb.append(String.format(Locale.ROOT, "%-24s %7.3f ms (%5d tris)   %7.3f ms (%6d tris)%n", label(rows.get(k)),
                    results[k][0], (int) results[k][1], results[k][2], (int) results[k][3]));
        }
        Files.writeString(out.resolve("bench.txt"), sb.toString());
        System.out.print(sb);
    }
}
