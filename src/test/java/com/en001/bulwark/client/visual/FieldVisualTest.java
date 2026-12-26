package com.en001.bulwark.client.visual;

import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldEventPayload;
import com.en001.bulwark.shape.ShapeMesher;
import com.en001.bulwark.shape.ShapeSpec;
import com.en001.bulwark.shape.ShieldTypeDef;
import com.en001.bulwark.visual.VisualDefs;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldVisualTest {
    static final Path RES = Path.of("src/main/resources");
    static FieldPreview.Looks looks;
    static Map<String, ShieldTypeDef> types;

    @BeforeAll
    static void load() throws IOException {
        FieldSettings.force(FieldSettings.DEFAULTS);
        looks = FieldPreview.Looks.load(RES);
        types = FieldPreview.types(RES);
    }

    @Test
    void builtInLooksAndIdentitiesLoadWithoutProblems() {
        assertEquals(List.of(), looks.problems.list, "look/identity problems");
        assertEquals(com.en001.bulwark.visual.StyleIds.BUILT_IN.size(), looks.styles.size(), "the owner's four looks (2026-11-30)");
        assertTrue(looks.identities.size() >= 15, "13 types + default + none");
    }

    @Test
    void everyShieldTypeHasItsOwnIdentityWithStructureAndAReveal() {
        assertEquals(13, types.size());
        for (String type : types.keySet()) {
            VisualDefs.IdentityDef id = looks.identities.get(ResourceLocation.parse(type));
            assertNotNull(id, "identity for " + type);
            assertTrue(id.revealTicks() > 0, type + ": reveal");
            assertNotNull(id.edge(), type + ": finished edges / ground contact");
            assertTrue(!id.layers().isEmpty() || type.endsWith("hull_skin"), type + ": identity layers");
        }
        assertNotNull(looks.identities.get(VisualRegistry.NO_TYPE_IDENTITY), "type-less fields get the ground contact");
        assertNotNull(looks.identities.get(VisualRegistry.DEFAULT_IDENTITY), "datapack types get a default identity");
    }

    @Test
    void identitiesAreDistinct() {
        Set<String> seen = new java.util.HashSet<>();
        for (String type : types.keySet()) {
            VisualDefs.IdentityDef id = looks.identities.get(ResourceLocation.parse(type));
            StringBuilder sig = new StringBuilder(id.revealCoord() + "/" + id.styleOpacity() + "/" + id.innerOpacity());
            for (VisualDefs.LayerDef l : id.layers()) {
                sig.append('|').append(l.type()).append(l.params());
            }
            assertTrue(seen.add(sig.toString()), type + " has the same identity as another type");
        }
    }

    @Test
    void builtInSoundsUseBulwarkSoundKeysOnly() throws IOException {
        Set<String> keys = Set.of("impact_light", "impact_kinetic", "impact_piercing", "impact_thermal", "impact_energy",
                "impact_shrapnel", "impact_explosive", "impact_heavy", "boom_far", "crackle_near", "overflow", "layer_lost",
                "reflect", "leak", "recharge_start", "recharge_full", "overheat", "critical", "type_change", "online", "rain");
        Pattern p = Pattern.compile("\"sound\"\\s*:\\s*\"([^\"]+)\"");
        int found = 0;
        try (Stream<Path> files = Files.walk(RES.resolve("assets/create_bulwark/create_bulwark"))) {
            for (Path f : files.filter(x -> x.toString().endsWith(".json")).toList()) {
                Matcher m = p.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) {
                    String s = m.group(1);
                    assertFalse(s.startsWith("minecraft:"), f + ": vanilla sound " + s);
                    if (s.startsWith("@")) {
                        assertTrue(keys.contains(s.substring(1)), f + ": unknown sound key " + s);
                        found++;
                    }
                }
            }
        }
        assertTrue(found > 50, "built-in reactions use sound keys");
    }

    @Test
    void liveReboundPerkShowsAContactWithoutTheRetiredMirrorIdentity() {
        FieldPreview.Sim s = sim("create_bulwark:bubble", "");
        assertTrue(s.def().perk(ShieldTypeDef.REBOUND).reflects());
        double[][] p = s.surface(0.1, 0.4, 1);
        s.event(FieldEventPayload.REFLECT, FieldPreview.K, 10, p[0], p[1], false, 40);
        assertFalse(s.st.impacts.empty());
        s.event(FieldEventPayload.COLLAPSE, "", 0, null, p[1], false, 41);
        assertTrue(s.st.impacts.empty());
        s.event(FieldEventPayload.HIT, FieldPreview.K, 10, null, p[1], false, 42);
        assertTrue(s.st.impacts.empty(), "no point supplied");
        s.event(FieldEventPayload.LEAK, FieldPreview.K, 10, p[0], p[1], false, 43);
        assertFalse(s.st.impacts.empty());
        s.event(FieldEventPayload.ONLINE, "", 0, null, p[1], false, 44);
        assertTrue(s.st.impacts.empty());

        var silent = new VisualDefs.RuleDef("reflect", Set.of(), 0, Float.MAX_VALUE, false, null, 1, true, List.of());
        s.look = new VisualRegistry.Resolved(s.look.style(), s.look.pattern(), s.look.animation(),
                new VisualDefs.ReactionDef(s.look.reactions().id(), List.of(silent)));
        s.event(FieldEventPayload.REFLECT, FieldPreview.K, 10, p[0], p[1], false, 45);
        assertTrue(s.st.impacts.empty(), "honour an explicit empty pack rule");
    }

    @Test
    void newEventNamesMatchTheReactionVocabulary() {
        for (byte e = 0; e <= FieldEventPayload.RECHARGE_FULL; e++) {
            assertTrue(VisualDefs.EVENTS.contains(FieldEventPayload.name(e)), "event " + e);
        }
        assertTrue(VisualDefs.EVENTS.containsAll(List.of("weak_zone_hit", "type_change", "overheat")));
        FieldEventPayload weak = new FieldEventPayload(net.minecraft.core.BlockPos.ZERO, FieldEventPayload.HIT, "x", 1, 0, 0, 0, 0, 1, 0,
                FieldEventPayload.FLAG_WEAK_ZONE);
        assertTrue(weak.weakZone());
    }

    @Test
    void weakZoneHitsFlareHarder() {
        double normal = hitBrightness(false), weak = hitBrightness(true);
        assertTrue(weak > normal * 1.4, "weak " + weak + " vs normal " + normal);
    }

    @Test
    void sustainedPressureStaysLocalAndFadesAfterTheHitsStop() {
        FieldPreview.Sim focused = sim("create_bulwark:dome", "create_bulwark:glass_bubble");
        FieldPreview.Sim dispersed = sim("create_bulwark:dome", "create_bulwark:glass_bubble");
        double[][] hit = focused.surface(1, 0.15, 0);
        double[][] opposite = focused.surface(-1, 0.15, 0);
        for (int index = 0; index < 3; index++) {
            int tick = 100 + index * 4;
            focused.event(FieldEventPayload.HIT, "create_bulwark:kinetic", 30, hit[0], hit[1], false, tick);
            double[][] point = index == 1 ? opposite : hit;
            dispersed.event(FieldEventPayload.HIT, "create_bulwark:kinetic", 30, point[0], point[1], false, tick);
        }
        assertTrue(remainingSurfaceLight(focused, 126) > 0.05, "a local mark outlasts the impact flash");
        assertEquals(0, remainingSurfaceLight(dispersed, 126));
        assertEquals(0, remainingSurfaceLight(focused, 165));
    }

    private static double remainingSurfaceLight(FieldPreview.Sim sim, int tick) {
        sim.st.cam.set(30, 10, 0);
        sim.st.prepareVertices(sim.st.cam, tick, sim.look.pattern());
        double light = 0;
        for (float value : sim.st.rip) {
            light += value;
        }
        return light;
    }

    @Test
    void crossfadeRemainsActiveOnTheSecondFrame() {
        FieldPreview.Sim s = sim("create_bulwark:dome", "create_bulwark:riveted_bulkhead");
        s.st.animate(s.world, s.status, s.look, 100, FieldSettings.DEFAULTS);
        double idleOpacity = s.st.frame.opacity;
        s.state = CoreState.STRAINED;
        s.rebuildStatus();
        s.st.animate(s.world, s.status, s.look, 120, FieldSettings.DEFAULTS);
        s.st.animate(s.world, s.status, s.look, 122, FieldSettings.DEFAULTS);
        double target = s.look.animation().state("strained").tracks().get("opacity").sample(2);
        double expected = idleOpacity + (target - idleOpacity) * 2 / s.look.animation().crossfade();
        assertEquals(expected, s.st.frame.opacity, 1e-8);
    }

    private static double hitBrightness(boolean weak) {
        FieldPreview.Sim s = sim("create_bulwark:dome", "");
        double[][] p = s.surface(1, 0.1, 0);
        s.event(FieldEventPayload.HIT, "create_bulwark:kinetic", 20, p[0], p[1], weak, 100);
        s.st.cam.set(30, 10, 0);
        s.st.prepareVertices(s.st.cam, 103, s.look.pattern());
        double sum = 0;
        for (int v = 0; v < s.st.mesh.count * 3; v++) {
            sum += s.st.rip[v];
        }
        return sum;
    }

    @Test
    void typeChangeKeepsTheOldShapeAsADissolvingGhost() {
        FieldPreview.Sim s = sim("create_bulwark:dome", "");
        s.typeId = "create_bulwark:lance";
        s.applyShape(200);
        assertNotNull(s.st.ghost, "old dome kept for the transition");
        assertTrue(s.st.ghost.count > 0 && s.st.mesh.count > 0, "both meshes present during the morph");
        s.st.animate(s.world, s.status, s.look, 200 + 30, FieldSettings.DEFAULTS);
        assertEquals(null, s.st.ghost, "ghost gone after the transition");
    }

    @Test
    void layerLossBreaksTheOuterShellAway() {
        FieldPreview.Sim s = sim("create_bulwark:layered_shell", "");
        float[] shell = s.st.mesh.coords.c[ShapeCoords.SHELL];
        boolean inner = false, outer = false;
        for (int v = 0; v < s.st.mesh.count * 3; v++) {
            inner |= shell[v] > 0.5f;
            outer |= shell[v] < 0.5f;
        }
        assertTrue(inner && outer, "two shells are told apart");
        s.outerSpent = true;
        s.applyShape(300);
        assertNotNull(s.st.ghost);
        assertTrue(s.st.ghostShatter, "outer shell shatters instead of dissolving");
    }

    @Test
    void groundContactAndFinishedEdges() {
        ShapeCoords dome = coords(ShapeSpec.dome(0.5, 0.5, 0.5, 8), -1);
        assertTrue(dome.flareSegments > 20, "ground ring");
        int air = 0;
        for (int i = 0; i < dome.strip.count * 3; i++) {
            if (dome.strip.kind[i] == 0) {
                air++;
            } else if (dome.strip.kind[i] == 1) {
                assertTrue(Math.abs(dome.strip.py[i] - dome.groundY) < 0.1, "flare lies on the ground");
            } else {
                assertTrue(Math.abs(dome.strip.py[i] - 0.5) < 0.01 || Math.abs(dome.strip.py[i] - 0.02) < 0.01, "skirt rows");
            }
        }
        assertEquals(0, air, "a dome has no open edge above the ground");
        ShapeCoords cap = coords(ShapeSpec.cap(0.5, 0.5, 0.5, 8, new double[]{0, 1, 0}, Math.toRadians(70)), -1);
        assertEquals(0, cap.flareSegments);
        assertTrue(cap.strip.count > 50, "finished rim ribbon");
        ShapeCoords sphere = coords(ShapeSpec.sphere(0.5, 20, 0.5, 4), -1);
        assertEquals(0, sphere.strip.count);
    }

    @Test
    void groundRingIsContinuous() {
        for (ShapeSpec spec : List.of(ShapeSpec.dome(0.5, 0.5, 0.5, 8), ShapeSpec.dome(0.5, 0.5, 0.5, 24),
                ShapeSpec.sphere(0.5, 0.5, 0.5, 6), ShapeSpec.band(0.5, 3.5, 0.5, 9, 3))) {
            ShapeCoords c = coords(spec, -1);
            assertTrue(c.groundNodeCount > 20, spec.kind() + ": ring");
            for (int i = 0; i < c.groundNodeCount; i++) {
                assertEquals(2, c.groundNeighbors[i].length, spec.kind() + ": node " + i + " joins two segments");
            }
            Map<String, double[]> at = new java.util.HashMap<>();
            for (int v = 0; v < c.strip.count * 3; v++) {
                if (c.strip.kind[v] != 1 || c.strip.alpha[v] <= 0) {
                    continue;
                }
                String k = c.strip.segment[v] + "/" + c.strip.alpha[v];
                double[] p = {c.strip.px[v], c.strip.pz[v]};
                double[] q = at.putIfAbsent(k, p);
                if (q != null) {
                    assertEquals(q[0], p[0], 1e-5, "shared ring point x");
                    assertEquals(q[1], p[1], 1e-5, "shared ring point z");
                }
            }
        }
    }

    @Test
    void ringWeightsFadeAtAirInsteadOfStopping() {
        int n = 12;
        int[][] ring = new int[n][];
        for (int i = 0; i < n; i++) {
            ring[i] = new int[]{(i + n - 1) % n, (i + 1) % n};
        }
        float[] w = new float[n];
        for (int i = 0; i < 6; i++) {
            w[i] = 1;
        }
        float[] b = FieldMath.blurAlongRing(w, ring, 2);
        assertTrue(b[2] > 0.9 && b[3] > 0.9, "deep in the solid run stays lit");
        assertTrue(b[5] > 0.5 && b[5] < 0.9, "the last solid node fades");
        assertTrue(b[6] > 0.15 && b[6] < 0.5, "the first air node keeps a little glow");
        assertTrue(b[8] < 0.05, "deep over air: nothing");
        float[] hole = new float[n];
        java.util.Arrays.fill(hole, 1f);
        hole[4] = 0;
        float[] h = FieldMath.blurAlongRing(hole, ring, 2);
        assertTrue(h[4] > 0.4, "a single missing block is a soft dip, not a notch");
    }

    @Test
    void hexMaskFollowsTheEdgesBetweenPointyTopCells() {
        var layer = looks.resolve("create_bulwark:deflector_screen").pattern().layers().stream()
                .filter(l -> l.type().endsWith("hex_lattice")).findFirst().orElseThrow();
        var mask = TexturePixels.generate(layer);
        assertTrue(mask.sample(0.25, 0) > 225, "horizontal neighbors meet at a lit edge");
        assertTrue(mask.sample(0.125, 0.25) > 225, "diagonal neighbors meet at a lit edge");
        assertTrue(mask.sample(0, 0.8 / 3) < 50, "the upper interior of the hex stays clear");
    }

    @Test
    void circuitAndGlyphTexturesTileAndLeaveSpace() {
        for (String type : List.of("circuit", "glyphs")) {
            VisualDefs.LayerDef l = new VisualDefs.LayerDef(type, type, VisualDefs.ColorSpec.WHITE, com.en001.bulwark.visual.Expr.constant(1),
                    1f, true, 0, 0, 0, 0, 1, null, null, Map.of("line_width", 0.08f, "cells", 8f));
            TexturePixels.Pixels p = TexturePixels.generate(l);
            int lit = 0, edge = 0;
            for (int i = 0; i < p.w() * p.h(); i++) {
                if ((p.a()[i] & 255) > 128) {
                    lit++;
                }
            }
            for (int y = 0; y < p.h(); y++) {
                edge += Math.abs((p.a()[y * p.w()] & 255) - (p.a()[y * p.w() + p.w() - 1] & 255)) > 200 ? 1 : 0;
            }
            double frac = lit / (double) (p.w() * p.h());
            assertTrue(frac > 0.02 && frac < 0.45, type + ": lit fraction " + frac);
            assertTrue(edge < p.h() / 8, type + ": wraps across the tile edge (" + edge + " hard seams)");
        }
    }

    @Test
    void hitOnlyAndInsetLayers() {
        FieldPreview.Sim s = sim("create_bulwark:dome", "create_bulwark:deflector_screen");
        s.st.cam.set(30, 10, 0);
        int[] before = countCells(s, 400);
        double[][] p = s.surface(1, 0.3, 0);
        s.event(com.en001.bulwark.network.FieldEventPayload.HIT, "create_bulwark:kinetic", 30, p[0], p[1], false, 400);
        int[] after = countCells(s, 402);
        assertEquals(0, before[0], "no cells before a hit");
        assertTrue(after[0] > 10, "cells light around the hit");
        FieldPreview.Sim v = sim("create_bulwark:dome", "create_bulwark:kinetic_barrier");
        VisualDefs.LayerDef outerRim = new VisualDefs.LayerDef("fresnel_rim", "rim_outer", new VisualDefs.ColorSpec(0xBE784B, null),
                com.en001.bulwark.visual.Expr.constant(0.4), 0f, true, 0, 0, 0, 0, 1, null, null, Map.of("power", 4.7f));
        VisualDefs.LayerDef innerRim = new VisualDefs.LayerDef("fresnel_rim", "rim_inner", new VisualDefs.ColorSpec(0xE2BD8A, null),
                com.en001.bulwark.visual.Expr.constant(0.3), 0f, true, 0, 0, 0, 0, 1, null, null, Map.of("power", 6f, "inset", 1.8f));
        v.look = new VisualRegistry.Resolved(v.look.style(), new VisualDefs.PatternDef(v.look.pattern().id(), 0f,
                List.of(outerRim, innerRim), Map.of(), List.of(), 0f), v.look.animation(), v.look.reactions());
        v.st.cam.set(30, 10, 0);
        double[] r = layerRadii(v, 500);
        assertTrue(r[1] < r[0] - 0.5, "inset shells sit inside the outer one: " + r[0] + " / " + r[1]);
    }

    private static int[] countCells(FieldPreview.Sim s, double now) {
        int[] n = {0};
        String[] cur = {""};
        FieldRenderer.Output o = new FieldRenderer.Output() {
            @Override
            public float begin(VisualDefs.LayerDef layer, boolean additive) {
                cur[0] = layer.id();
                return 1;
            }

            @Override
            public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
                if (cur[0].equals("cells") && a > 0) {
                    n[0]++;
                }
            }
        };
        s.st.animate(s.world, s.status, s.look, now, FieldSettings.DEFAULTS);
        FieldRenderer.drawField(s.st, s.look, s.identity, s.status, now, FieldSettings.DEFAULTS, false, true, o);
        return n;
    }

    private static double[] layerRadii(FieldPreview.Sim s, double now) {
        java.util.Map<String, double[]> acc = new java.util.HashMap<>();
        String[] cur = {""};
        FieldRenderer.FieldMesh m = s.st.mesh;
        FieldRenderer.Output o = new FieldRenderer.Output() {
            @Override
            public float begin(VisualDefs.LayerDef layer, boolean additive) {
                cur[0] = layer.id();
                return 1;
            }

            @Override
            public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
                double[] sum = acc.computeIfAbsent(cur[0], k -> new double[2]);
                sum[0] += Math.sqrt((x - m.pivotX) * (x - m.pivotX) + (y - m.pivotY) * (y - m.pivotY) + (z - m.pivotZ) * (z - m.pivotZ));
                sum[1]++;
            }
        };
        s.st.animate(s.world, s.status, s.look, now, FieldSettings.DEFAULTS);
        FieldRenderer.drawField(s.st, s.look, s.identity, s.status, now, FieldSettings.DEFAULTS, false, true, o);
        double[] outer = acc.get("rim_outer"), inner = acc.get("rim_inner");
        return new double[]{outer[0] / outer[1], inner[0] / inner[1]};
    }

    @Test
    void depthPassIsOffWithoutShaders() {
        assertEquals(FieldStage.DEPTH_NONE, FieldStage.depthMode(), "no Iris in tests: no depth pass");
    }

    @Test
    void powerCurvesAreGentleAndNeutralAtNormalPower() {
        assertEquals(1.0, FieldMath.powerGlow(1), 1e-9);
        assertEquals(1.0, FieldMath.powerFilm(1), 1e-9);
        assertTrue(FieldMath.powerGlow(0.5) < 1 && FieldMath.powerGlow(3) > FieldMath.powerGlow(2) && FieldMath.powerGlow(2) > 1);
        assertTrue(FieldMath.powerGlow(3) < 1.35, "never washes out");
        assertEquals(FieldMath.powerGlow(3), FieldMath.powerGlow(50), 1e-9, "clamped to the E2 range");
        assertEquals(1.0, FieldMath.powerGlow(Double.NaN), 1e-9);
    }

    @Test
    void morePowerLooksBrighterAndDenser() {
        double[] weak = light("create_bulwark:dome", "create_bulwark:kinetic_barrier", 0.5, false);
        double[] normal = light("create_bulwark:dome", "create_bulwark:kinetic_barrier", 1, false);
        double[] strong = light("create_bulwark:dome", "create_bulwark:kinetic_barrier", 3, false);
        assertTrue(weak[0] < normal[0] && normal[0] < strong[0], "light: " + weak[0] + " < " + normal[0] + " < " + strong[0]);
        assertTrue(weak[2] < normal[2] && normal[2] < strong[2], "base film alpha: " + weak[2] + " < " + normal[2] + " < " + strong[2]);
    }

    @Test
    void shaderGlowBoostsOnlyGlowingLayersAndOnlyUnderShaders() {
        try {
            double[] off = light("create_bulwark:dome", "create_bulwark:deflector_screen", 1, false);
            double[] on = light("create_bulwark:dome", "create_bulwark:deflector_screen", 1, true);
            assertTrue(on[1] > off[1] * 1.2, "glowing layers stronger under shaders: " + off[1] + " -> " + on[1]);
            assertEquals(off[0] - off[1], on[0] - on[1], 1e-6 * Math.max(1, off[0]), "alpha-blended layers unchanged");
        } finally {
            FieldStage.forceShaders(null);
        }
    }

    private static double[] light(String type, String style, double power, boolean shaders) {
        FieldStage.forceShaders(shaders);
        FieldPreview.Sim s = sim(type, style);
        s.power = power;
        s.rebuildStatus();
        s.st.cam.set(30, 10, 0);
        double[] sum = new double[3];
        boolean[] add = {false};
        String[] cur = {""};
        FieldRenderer.Output o = new FieldRenderer.Output() {
            @Override
            public float begin(VisualDefs.LayerDef layer, boolean additive) {
                add[0] = additive;
                cur[0] = layer.id();
                return 1;
            }

            @Override
            public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
                double light = add[0] ? r + g + b : (r + g + b) * a / 255.0;
                sum[0] += light;
                if (add[0]) {
                    sum[1] += light;
                }
                if (cur[0].equals("base")) {
                    sum[2] += a;
                }
            }
        };
        double now = 500;
        s.st.animate(s.world, s.status, s.look, now, FieldSettings.DEFAULTS);
        FieldRenderer.drawField(s.st, s.look, s.identity, s.status, now, FieldSettings.DEFAULTS, false, true, o);
        return sum;
    }

    @Test
    void weakZoneWeightFollowsTheRealZone() {
        ShapeSpec capsule = ShapeSpec.capsule(0.5, 3, 0.5, new double[]{1, 0, 0}, 6, 3);
        int capEnd = ShapeSpec.Zone.CAP_END.ordinal();
        assertTrue(ShapeCoords.zoneWeight(capsule, capEnd, 0.5 + 8.5, 3, 0.5) > 0.9, "cap end");
        assertTrue(ShapeCoords.zoneWeight(capsule, capEnd, 0.5, 6, 0.5) < 0.01, "body");
        assertEquals(0, ShapeCoords.zoneWeight(capsule, ShapeSpec.Zone.RIM.ordinal(), 9, 3, 0.5), "only the type's own zone");
    }

    @Test
    void axialUvsHaveNoSeamJump() {
        ShapeCoords c = coords(ShapeSpec.dome(0.5, 0.5, 0.5, 8), -1);
        for (int t = 0; t < c.au.length / 3; t++) {
            float lo = Math.min(c.au[t * 3], Math.min(c.au[t * 3 + 1], c.au[t * 3 + 2]));
            float hi = Math.max(c.au[t * 3], Math.max(c.au[t * 3 + 1], c.au[t * 3 + 2]));
            assertTrue(hi - lo < 0.5f, "triangle " + t + " wraps the seam");
        }
    }

    @Test
    void dentSettlesToRest() {
        assertEquals(0, FieldState.dentEnvelope(0));
        assertEquals(0, FieldState.dentEnvelope(1));
        assertTrue(FieldState.dentEnvelope(0.15) > 0.3, "pushes in");
        boolean overshoot = false;
        for (double t = 0.2; t < 1; t += 0.01) {
            overshoot |= FieldState.dentEnvelope(t) < -0.02;
        }
        assertTrue(overshoot, "springs back past rest (reads as elastic)");
    }

    @Test
    void analyticShapesUseDistanceLevels() {
        double area = 400;
        int near = FieldRenderer.FieldMesh.chooseBudget(area, 1, -1), far = FieldRenderer.FieldMesh.chooseBudget(area, 46, -1);
        assertTrue(near > far, "more triangles close up");
        assertTrue(far <= 700, "few triangles at normal distance");
        assertEquals(far, FieldRenderer.FieldMesh.chooseBudget(area, 50, far), "hysteresis");
    }

    @Test
    void perFrameTriangleCountAtNormalDistance() {
        FieldRenderer.Output nul = nullOutput();
        for (String type : types.keySet()) {
            if (types.get(type).ground() == null) {
                continue;
            }
            FieldPreview.Sim s = sim(type, "");
            double[] tgt = FieldPreview.target(s);
            double[] eye = FieldPreview.orbit(tgt, 46, 38, 18);
            s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
            for (int i = 0; i < 4; i++) {
                s.st.animate(s.world, s.status, s.look, 1000 + i, FieldSettings.DEFAULTS);
                FieldRenderer.drawField(s.st, s.look, s.identity, s.status, 1000 + i, FieldSettings.DEFAULTS, false, true, nul);
            }
            assertTrue(s.st.mesh.count <= 1500, type + ": " + s.st.mesh.count + " triangles at 46 blocks");
        }
    }

    @Test
    @Tag("perf")
    void perFrameWorkStaysInBudgetAtNormalDistance() {
        FieldRenderer.Output nul = nullOutput();
        long total = 0;
        int frames = 0;
        for (String type : types.keySet()) {
            if (types.get(type).ground() == null) {
                continue;
            }
            FieldPreview.Sim s = sim(type, "");
            double[] tgt = FieldPreview.target(s);
            double[] eye = FieldPreview.orbit(tgt, 46, 38, 18);
            s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
            for (int i = 0; i < 400; i++) {
                long t0 = System.nanoTime();
                s.st.animate(s.world, s.status, s.look, 1000 + i, FieldSettings.DEFAULTS);
                FieldRenderer.drawField(s.st, s.look, s.identity, s.status, 1000 + i, FieldSettings.DEFAULTS, false, true, nul);
                if (i >= 200) {
                    total += System.nanoTime() - t0;
                    frames++;
                }
            }
        }
        double ms = total / 1e6 / frames;
        System.out.println("[perfCheck] mean " + ms + " ms per field-frame");
        assertTrue(ms < 3.0, "mean " + ms + " ms per field-frame (target <= 1 ms in game)");
    }

    private static FieldRenderer.Output nullOutput() {
        return new FieldRenderer.Output() {
            @Override
            public float begin(VisualDefs.LayerDef layer, boolean additive) {
                return 1;
            }

            @Override
            public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
            }
        };
    }

    static FieldPreview.Sim sim(String type, String style) {
        FieldPreview.Sim s = new FieldPreview.Sim(looks, types);
        s.typeId = type;
        s.style = style;
        s.state = CoreState.ONLINE;
        s.applyShape(0);
        FieldPreview.settle(s, 40);
        return s;
    }

    static ShapeCoords coords(ShapeSpec spec, int weakZone) {
        var m = ShapeMesher.mesh(spec, 4000, 0.3);
        ShapeCoords c = new ShapeCoords();
        c.compute(m.count(), m.px(), m.py(), m.pz(), m.vnx(), m.vny(), m.vnz(), spec, null, weakZone, false);
        return c;
    }
}
