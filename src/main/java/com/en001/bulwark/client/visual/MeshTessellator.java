package com.en001.bulwark.client.visual;

import java.util.HashMap;
import java.util.Map;

final class MeshTessellator {
    static final int MAX_TRIANGLES = 65_536;
    private static final double POSITION_QUANTUM = 4096.0;
    private static final double EPSILON = 1.0e-9;

    private MeshTessellator() {
    }

    static int desiredLevel(double distance, double nearDistance) {
        double near = Math.max(1.0, nearDistance);
        if (distance <= near * 0.25) {
            return 3;
        }
        if (distance <= near * 0.5) {
            return 2;
        }
        return distance <= near ? 1 : 0;
    }

    static double surfaceDistance(double centerDistance, double shapeRadius) {
        return Math.max(0, centerDistance - Math.max(0, shapeRadius));
    }

    static double clampDisplacement(double displacement, double shortestEdge) {
        double limit = Math.max(0, shortestEdge) * 0.18;
        return Math.max(-limit, Math.min(limit, displacement));
    }

    static int boundedLevel(int triangleCount, int requested) {
        int level = 0;
        long count = Math.max(0, triangleCount);
        int target = Math.max(0, Math.min(3, requested));
        while (level < target && count <= MAX_TRIANGLES / 4L) {
            count *= 4;
            level++;
        }
        return level;
    }

    static MeshData refine(MeshData source, int requested, boolean spherical,
                           double centerX, double centerY, double centerZ, double radius) {
        if (source.count() <= 0) {
            return source;
        }
        int level = boundedLevel(source.count(), requested);
        MeshData result = smooth(source, spherical, centerX, centerY, centerZ, radius);
        for (int i = 0; i < level; i++) {
            result = subdivide(result, spherical, centerX, centerY, centerZ, radius);
        }
        return result;
    }

    private static MeshData smooth(MeshData source, boolean spherical,
                                   double centerX, double centerY, double centerZ, double radius) {
        int triangles = source.count();
        float[] faceX = new float[triangles], faceY = new float[triangles], faceZ = new float[triangles];
        Map<VertexKey, NormalSum> sums = new HashMap<>(triangles * 2);

        for (int tri = 0; tri < triangles; tri++) {
            int a = tri * 3, b = a + 1, c = a + 2;
            double abX = source.px()[b] - source.px()[a];
            double abY = source.py()[b] - source.py()[a];
            double abZ = source.pz()[b] - source.pz()[a];
            double acX = source.px()[c] - source.px()[a];
            double acY = source.py()[c] - source.py()[a];
            double acZ = source.pz()[c] - source.pz()[a];
            double nx = abY * acZ - abZ * acY;
            double ny = abZ * acX - abX * acZ;
            double nz = abX * acY - abY * acX;
            double referenceDot = nx * source.nx()[tri] + ny * source.ny()[tri] + nz * source.nz()[tri];
            if (referenceDot < 0) {
                nx = -nx;
                ny = -ny;
                nz = -nz;
            }
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (length <= EPSILON) {
                nx = source.nx()[tri];
                ny = source.ny()[tri];
                nz = source.nz()[tri];
                length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            }
            if (length > EPSILON) {
                nx /= length;
                ny /= length;
                nz /= length;
            } else {
                nx = 0;
                ny = 1;
                nz = 0;
            }
            faceX[tri] = (float) nx;
            faceY[tri] = (float) ny;
            faceZ[tri] = (float) nz;

            double weight = Math.max(EPSILON, Math.sqrt(
                    (abY * acZ - abZ * acY) * (abY * acZ - abZ * acY)
                            + (abZ * acX - abX * acZ) * (abZ * acX - abX * acZ)
                            + (abX * acY - abY * acX) * (abX * acY - abY * acX)));
            accumulate(sums, source, a, nx * weight, ny * weight, nz * weight);
            accumulate(sums, source, b, nx * weight, ny * weight, nz * weight);
            accumulate(sums, source, c, nx * weight, ny * weight, nz * weight);
        }

        float[] vertexX = new float[triangles * 3], vertexY = new float[triangles * 3], vertexZ = new float[triangles * 3];
        for (int vertex = 0; vertex < triangles * 3; vertex++) {
            double nx, ny, nz;
            if (spherical && radius > EPSILON) {
                nx = source.px()[vertex] - centerX;
                ny = source.py()[vertex] - centerY;
                nz = source.pz()[vertex] - centerZ;
            } else {
                NormalSum sum = sums.get(key(source.px()[vertex], source.py()[vertex], source.pz()[vertex]));
                nx = sum == null ? source.vnx()[vertex] : sum.x;
                ny = sum == null ? source.vny()[vertex] : sum.y;
                nz = sum == null ? source.vnz()[vertex] : sum.z;
            }
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (length <= EPSILON) {
                nx = 0;
                ny = 1;
                nz = 0;
            } else {
                nx /= length;
                ny /= length;
                nz /= length;
            }
            vertexX[vertex] = (float) nx;
            vertexY[vertex] = (float) ny;
            vertexZ[vertex] = (float) nz;
        }
        return new MeshData(source.version(), triangles,
                source.px(), source.py(), source.pz(), faceX, faceY, faceZ,
                vertexX, vertexY, vertexZ, source.tu(), source.tv());
    }

    private static void accumulate(Map<VertexKey, NormalSum> sums, MeshData source, int vertex,
                                   double nx, double ny, double nz) {
        VertexKey key = key(source.px()[vertex], source.py()[vertex], source.pz()[vertex]);
        sums.computeIfAbsent(key, ignored -> new NormalSum()).add(nx, ny, nz);
    }

    private static MeshData subdivide(MeshData source, boolean spherical,
                                      double centerX, double centerY, double centerZ, double radius) {
        int triangles = source.count();
        int refinedCount = triangles * 4;
        float[] px = new float[refinedCount * 3], py = new float[refinedCount * 3], pz = new float[refinedCount * 3];
        float[] tu = new float[refinedCount * 3], tv = new float[refinedCount * 3];
        float[] vnx = new float[refinedCount * 3], vny = new float[refinedCount * 3], vnz = new float[refinedCount * 3];
        float[] nx = new float[refinedCount], ny = new float[refinedCount], nz = new float[refinedCount];

        for (int tri = 0; tri < triangles; tri++) {
            int offset = tri * 3;
            Vertex a = vertex(source, offset);
            Vertex b = vertex(source, offset + 1);
            Vertex c = vertex(source, offset + 2);
            Vertex ab = midpoint(a, b, source, tri, spherical, centerX, centerY, centerZ, radius);
            Vertex bc = midpoint(b, c, source, tri, spherical, centerX, centerY, centerZ, radius);
            Vertex ca = midpoint(c, a, source, tri, spherical, centerX, centerY, centerZ, radius);
            int out = tri * 4;
            putTriangle(out, a, ab, ca, source, tri, px, py, pz, nx, ny, nz, vnx, vny, vnz, tu, tv);
            putTriangle(out + 1, ab, b, bc, source, tri, px, py, pz, nx, ny, nz, vnx, vny, vnz, tu, tv);
            putTriangle(out + 2, ca, bc, c, source, tri, px, py, pz, nx, ny, nz, vnx, vny, vnz, tu, tv);
            putTriangle(out + 3, ab, bc, ca, source, tri, px, py, pz, nx, ny, nz, vnx, vny, vnz, tu, tv);
        }
        return new MeshData(source.version(), refinedCount, px, py, pz, nx, ny, nz, vnx, vny, vnz, tu, tv);
    }

    private static Vertex midpoint(Vertex a, Vertex b, MeshData source, int tri, boolean spherical,
                                   double centerX, double centerY, double centerZ, double radius) {
        double x, y, z;
        if (spherical && radius > EPSILON) {
            x = (a.x + b.x) * 0.5;
            y = (a.y + b.y) * 0.5;
            z = (a.z + b.z) * 0.5;
        } else {
            double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
            double aDot = dx * a.nx + dy * a.ny + dz * a.nz;
            double bDot = -dx * b.nx - dy * b.ny - dz * b.nz;
            double cAx = (2 * a.x + b.x - aDot * a.nx) / 3;
            double cAy = (2 * a.y + b.y - aDot * a.ny) / 3;
            double cAz = (2 * a.z + b.z - aDot * a.nz) / 3;
            double cBx = (2 * b.x + a.x - bDot * b.nx) / 3;
            double cBy = (2 * b.y + a.y - bDot * b.ny) / 3;
            double cBz = (2 * b.z + a.z - bDot * b.nz) / 3;
            x = (a.x + b.x) * 0.125 + (cAx + cBx) * 0.375;
            y = (a.y + b.y) * 0.125 + (cAy + cBy) * 0.375;
            z = (a.z + b.z) * 0.125 + (cAz + cBz) * 0.375;
        }

        double nx = a.nx + b.nx, ny = a.ny + b.ny, nz = a.nz + b.nz;
        if (spherical && radius > EPSILON) {
            nx = x - centerX;
            ny = y - centerY;
            nz = z - centerZ;
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (length > EPSILON) {
                x = centerX + nx * radius / length;
                y = centerY + ny * radius / length;
                z = centerZ + nz * radius / length;
            }
        }
        double normalLength = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (normalLength > EPSILON) {
            nx /= normalLength;
            ny /= normalLength;
            nz /= normalLength;
        } else {
            nx = source.nx()[tri];
            ny = source.ny()[tri];
            nz = source.nz()[tri];
        }
        return new Vertex(x, y, z, nx, ny, nz, (a.u + b.u) * 0.5, (a.v + b.v) * 0.5);
    }

    private static void putTriangle(int tri, Vertex a, Vertex b, Vertex c, MeshData source, int parent,
                                    float[] px, float[] py, float[] pz, float[] nx, float[] ny, float[] nz,
                                    float[] vnx, float[] vny, float[] vnz, float[] tu, float[] tv) {
        putVertex(tri * 3, a, px, py, pz, vnx, vny, vnz, tu, tv);
        putVertex(tri * 3 + 1, b, px, py, pz, vnx, vny, vnz, tu, tv);
        putVertex(tri * 3 + 2, c, px, py, pz, vnx, vny, vnz, tu, tv);
        double abX = b.x - a.x, abY = b.y - a.y, abZ = b.z - a.z;
        double acX = c.x - a.x, acY = c.y - a.y, acZ = c.z - a.z;
        double faceX = abY * acZ - abZ * acY;
        double faceY = abZ * acX - abX * acZ;
        double faceZ = abX * acY - abY * acX;
        double referenceDot = faceX * source.nx()[parent] + faceY * source.ny()[parent] + faceZ * source.nz()[parent];
        if (referenceDot < 0) {
            faceX = -faceX;
            faceY = -faceY;
            faceZ = -faceZ;
        }
        double length = Math.sqrt(faceX * faceX + faceY * faceY + faceZ * faceZ);
        if (length <= EPSILON) {
            nx[tri] = source.nx()[parent];
            ny[tri] = source.ny()[parent];
            nz[tri] = source.nz()[parent];
        } else {
            nx[tri] = (float) (faceX / length);
            ny[tri] = (float) (faceY / length);
            nz[tri] = (float) (faceZ / length);
        }
    }

    private static void putVertex(int index, Vertex v, float[] px, float[] py, float[] pz,
                                  float[] vnx, float[] vny, float[] vnz, float[] tu, float[] tv) {
        px[index] = (float) v.x;
        py[index] = (float) v.y;
        pz[index] = (float) v.z;
        vnx[index] = (float) v.nx;
        vny[index] = (float) v.ny;
        vnz[index] = (float) v.nz;
        tu[index] = (float) v.u;
        tv[index] = (float) v.v;
    }

    private static Vertex vertex(MeshData mesh, int index) {
        return new Vertex(mesh.px()[index], mesh.py()[index], mesh.pz()[index],
                mesh.vnx()[index], mesh.vny()[index], mesh.vnz()[index],
                mesh.tu()[index], mesh.tv()[index]);
    }

    private static VertexKey key(float x, float y, float z) {
        return new VertexKey(Math.round(x * POSITION_QUANTUM), Math.round(y * POSITION_QUANTUM),
                Math.round(z * POSITION_QUANTUM));
    }

    private record Vertex(double x, double y, double z, double nx, double ny, double nz, double u, double v) {
    }

    private record VertexKey(long x, long y, long z) {
    }

    private static final class NormalSum {
        private double x, y, z;

        private void add(double nx, double ny, double nz) {
            x += nx;
            y += ny;
            z += nz;
        }
    }
}
