package com.en001.bulwark.client.visual;

import com.en001.bulwark.visual.Keyframes;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeshTessellatorTest {
    @Test
    void subdivisionAddsBoundedSmoothTriangles() {
        MeshData source = mesh(
                new float[]{0, 1, 0}, new float[]{0, 0, 1}, new float[]{0, 0, 0},
                new float[]{0}, new float[]{0}, new float[]{1});

        MeshData refined = MeshTessellator.refine(source, 1, false, 0, 0, 0, 0);

        assertEquals(4, refined.count());
        for (int vertex = 0; vertex < refined.count() * 3; vertex++) {
            double length = Math.sqrt(refined.vnx()[vertex] * refined.vnx()[vertex]
                    + refined.vny()[vertex] * refined.vny()[vertex]
                    + refined.vnz()[vertex] * refined.vnz()[vertex]);
            assertEquals(1, length, 1.0e-6);
        }
    }

    @Test
    void rendererMeshAllocatesDerivedEdgesAfterRawVertexBuffers() {
        FieldRenderer.FieldMesh rendererMesh = new FieldRenderer.FieldMesh();
        rendererMesh.px = new float[3];

        rendererMesh.load(mesh(
                new float[]{0, 1, 0}, new float[]{0, 0, 1}, new float[]{0, 0, 0},
                new float[]{0}, new float[]{0}, new float[]{1}));

        assertEquals(3, rendererMesh.shortestEdge.length);
        assertEquals(1, rendererMesh.shortestEdge[0], 1.0e-6);
    }

    @Test
    void sharedVerticesReceiveAreaWeightedSmoothNormals() {
        MeshData source = mesh(
                new float[]{0, 1, 0, 1, 0, 0},
                new float[]{0, 0, 1, 0, 0, 0},
                new float[]{0, 0, 0, 0, 0, 1},
                new float[]{0, 0}, new float[]{0, 1}, new float[]{1, 0});

        MeshData smoothed = MeshTessellator.refine(source, 0, false, 0, 0, 0, 0);

        assertEquals(1 / Math.sqrt(2), smoothed.vny()[0], 1.0e-6);
        assertEquals(1 / Math.sqrt(2), smoothed.vnz()[0], 1.0e-6);
        assertEquals(smoothed.vny()[0], smoothed.vny()[4], 1.0e-6);
        assertEquals(smoothed.vnz()[0], smoothed.vnz()[4], 1.0e-6);
    }

    @Test
    void sphericalSubdivisionProjectsNewVerticesToTheSurface() {
        MeshData source = mesh(
                new float[]{1, 0, 0}, new float[]{0, 1, 0}, new float[]{0, 0, 1},
                new float[]{1}, new float[]{1}, new float[]{1});

        MeshData refined = MeshTessellator.refine(source, 1, true, 0, 0, 0, 1);

        assertEquals(4, refined.count());
        for (int vertex = 0; vertex < refined.count() * 3; vertex++) {
            double length = Math.sqrt(refined.px()[vertex] * refined.px()[vertex]
                    + refined.py()[vertex] * refined.py()[vertex]
                    + refined.pz()[vertex] * refined.pz()[vertex]);
            assertEquals(1, length, 1.0e-6);
        }
    }

    @Test
    void lodAndTriangleCapBoundRefinementWork() {
        assertEquals(3, MeshTessellator.desiredLevel(8, 48));
        assertEquals(2, MeshTessellator.desiredLevel(24, 48));
        assertEquals(1, MeshTessellator.desiredLevel(48, 48));
        assertEquals(0, MeshTessellator.desiredLevel(49, 48));
        assertEquals(3, MeshTessellator.desiredLevel(MeshTessellator.surfaceDistance(32, 32), 48));
        assertEquals(2, MeshTessellator.desiredLevel(MeshTessellator.surfaceDistance(56, 32), 48));
        assertEquals(2, MeshTessellator.boundedLevel(4096, 3));
        assertEquals(3, MeshTessellator.boundedLevel(1024, 3));
        assertEquals(0, MeshTessellator.boundedLevel(16_385, 3));
        assertTrue(MeshTessellator.boundedLevel(256, 3) <= 3);
    }

    @Test
    void refinedGroundDomeHasSmallEdgesAndStaysOnItsHemisphere() {
        double radius = 32;
        MeshData source = hemisphere(radius, 16, 32);

        MeshData refined = MeshTessellator.refine(source, 3, true, 0, 0, 0, radius);

        assertEquals(63_488, refined.count());
        double longestEdge = 0;
        for (int tri = 0; tri < refined.count(); tri++) {
            int offset = tri * 3;
            for (int corner = 0; corner < 3; corner++) {
                int vertex = offset + corner;
                double x = refined.px()[vertex], y = refined.py()[vertex], z = refined.pz()[vertex];
                assertEquals(radius, Math.sqrt(x * x + y * y + z * z), 1.0e-3);
                assertTrue(y >= -1.0e-4);
                int next = offset + (corner + 1) % 3;
                double dx = x - refined.px()[next];
                double dy = y - refined.py()[next];
                double dz = z - refined.pz()[next];
                longestEdge = Math.max(longestEdge, Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
        }
        assertTrue(longestEdge < 0.9, "Near-field dome edges should not remain visibly coarse");
    }

    @Test
    void animatedDeformationIsBoundedByLocalTriangleSize() {
        assertEquals(0.09, MeshTessellator.clampDisplacement(1, 0.5), 1.0e-9);
        assertEquals(-0.09, MeshTessellator.clampDisplacement(-1, 0.5), 1.0e-9);
        assertEquals(0.05, MeshTessellator.clampDisplacement(0.05, 1), 1.0e-9);
    }

    @Test
    void animationFramesCrossfadeBaseAndLayerTracks() {
        FieldState.Frame from = new FieldState.Frame();
        from.opacity = 0.2;
        from.tracks = Map.of("layer:0.opacity", keyframe(0.2));

        FieldState.Frame to = new FieldState.Frame();
        to.opacity = 0.8;
        to.tracks = Map.of("layer:0.opacity", keyframe(0.8));
        FieldState.FrameSnapshot snapshot = from.snapshot();

        to.blendFrom(snapshot, 0.5);

        assertEquals(0.5, to.opacity, 1.0e-9);
        assertEquals(0.5, to.layerOpacity(0, "rim"), 1.0e-7);
    }

    private static Keyframes keyframe(double value) {
        return Keyframes.of(java.util.List.of(new float[]{0, (float) value}), java.util.List.of("linear"));
    }

    private static MeshData mesh(float[] px, float[] py, float[] pz, float[] nx, float[] ny, float[] nz) {
        int triangles = nx.length;
        float[] vertexX = new float[triangles * 3], vertexY = new float[triangles * 3], vertexZ = new float[triangles * 3];
        for (int tri = 0; tri < triangles; tri++) {
            for (int corner = 0; corner < 3; corner++) {
                vertexX[tri * 3 + corner] = nx[tri];
                vertexY[tri * 3 + corner] = ny[tri];
                vertexZ[tri * 3 + corner] = nz[tri];
            }
        }
        return new MeshData(1, triangles, px, py, pz, nx, ny, nz,
                vertexX, vertexY, vertexZ, new float[triangles * 3], new float[triangles * 3]);
    }

    private static MeshData hemisphere(double radius, int rings, int segments) {
        int triangleCount = segments + (rings - 1) * segments * 2;
        float[] px = new float[triangleCount * 3], py = new float[triangleCount * 3], pz = new float[triangleCount * 3];
        float[] nx = new float[triangleCount], ny = new float[triangleCount], nz = new float[triangleCount];
        float[] vnx = new float[triangleCount * 3], vny = new float[triangleCount * 3], vnz = new float[triangleCount * 3];
        float[][][] points = new float[rings + 1][segments][3];
        for (int ring = 0; ring <= rings; ring++) {
            double phi = Math.PI * 0.5 * ring / rings;
            double ringRadius = radius * Math.sin(phi);
            for (int segment = 0; segment < segments; segment++) {
                double theta = Math.PI * 2 * segment / segments;
                points[ring][segment][0] = (float) (ringRadius * Math.cos(theta));
                points[ring][segment][1] = (float) (radius * Math.cos(phi));
                points[ring][segment][2] = (float) (ringRadius * Math.sin(theta));
            }
        }

        int tri = 0;
        for (int segment = 0; segment < segments; segment++) {
            int next = (segment + 1) % segments;
            putTriangle(tri++, points[0][0], points[1][next], points[1][segment], px, py, pz, nx, ny, nz, vnx, vny, vnz);
        }
        for (int ring = 2; ring <= rings; ring++) {
            for (int segment = 0; segment < segments; segment++) {
                int next = (segment + 1) % segments;
                putTriangle(tri++, points[ring - 1][segment], points[ring][next], points[ring][segment],
                        px, py, pz, nx, ny, nz, vnx, vny, vnz);
                putTriangle(tri++, points[ring - 1][segment], points[ring - 1][next], points[ring][next],
                        px, py, pz, nx, ny, nz, vnx, vny, vnz);
            }
        }
        return new MeshData(1, triangleCount, px, py, pz, nx, ny, nz, vnx, vny, vnz,
                new float[triangleCount * 3], new float[triangleCount * 3]);
    }

    private static void putTriangle(int tri, float[] a, float[] b, float[] c,
                                    float[] px, float[] py, float[] pz,
                                    float[] nx, float[] ny, float[] nz,
                                    float[] vnx, float[] vny, float[] vnz) {
        double abX = b[0] - a[0], abY = b[1] - a[1], abZ = b[2] - a[2];
        double acX = c[0] - a[0], acY = c[1] - a[1], acZ = c[2] - a[2];
        double faceX = abY * acZ - abZ * acY;
        double faceY = abZ * acX - abX * acZ;
        double faceZ = abX * acY - abY * acX;
        double centerX = (a[0] + b[0] + c[0]) / 3.0;
        double centerY = (a[1] + b[1] + c[1]) / 3.0;
        double centerZ = (a[2] + b[2] + c[2]) / 3.0;
        if (faceX * centerX + faceY * centerY + faceZ * centerZ < 0) {
            float[] swap = b;
            b = c;
            c = swap;
            faceX = -faceX;
            faceY = -faceY;
            faceZ = -faceZ;
        }
        double faceLength = Math.sqrt(faceX * faceX + faceY * faceY + faceZ * faceZ);
        nx[tri] = (float) (faceX / faceLength);
        ny[tri] = (float) (faceY / faceLength);
        nz[tri] = (float) (faceZ / faceLength);
        float[][] vertices = {a, b, c};
        for (int corner = 0; corner < 3; corner++) {
            int vertex = tri * 3 + corner;
            float[] point = vertices[corner];
            px[vertex] = point[0];
            py[vertex] = point[1];
            pz[vertex] = point[2];
            double length = Math.sqrt(point[0] * point[0] + point[1] * point[1] + point[2] * point[2]);
            vnx[vertex] = (float) (point[0] / length);
            vny[vertex] = (float) (point[1] / length);
            vnz[vertex] = (float) (point[2] / length);
        }
    }
}
