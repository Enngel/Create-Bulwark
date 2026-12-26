package com.en001.bulwark.client.visual;

import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static com.en001.bulwark.network.FieldEventPayload.*;

final class ImpactTraces {
    static final int LIMIT = 4;
    private static final double LIFE = 10;
    private static final double H = Math.sqrt(0.75);
    private static final double[] X = {1, 0.5, -0.5, -1, -0.5, 0.5, 1};
    private static final double[] Y = {0, H, H, 0, -H, -H, 0};
    private final Trace[] traces = new Trace[LIMIT];
    private int size;

    void clear() {
        size = 0;
    }

    boolean empty() {
        return size == 0;
    }

    void add(byte kind, Vec3 point, Vec3 direction, double now, double length, int color, FieldSettings set) {
        int cap = Math.min(LIMIT, set.maxRipples());
        if (cap <= 0 || set.effectIntensity() <= 0 || set.opacity() <= 0 || !Double.isFinite(now)
                || !Double.isFinite(point.lengthSqr()) || !Double.isFinite(direction.lengthSqr())
                || direction.lengthSqr() < 1e-8 || !Double.isFinite(length) || length <= 0
                || (kind != HIT && kind != REFLECT && kind != DEFLECT && kind != LEAK)) {
            return;
        }
        size = Math.min(size, cap);
        int slot = 0;
        while (slot < size) {
            Trace old = traces[slot];
            if (Math.abs(now - old.start) <= 1 && old.point.distanceToSqr(point) < 0.04) {
                if (kind == HIT || old.kind == kind) {
                    return;
                }
                break;
            }
            slot++;
        }
        if (slot == size && size < cap) {
            size++;
        }
        slot = Math.min(slot, size - 1);
        Trace trace = traces[slot];
        if (trace == null) {
            trace = new Trace();
        }
        System.arraycopy(traces, 0, traces, 1, slot);
        traces[0] = trace;
        trace.kind = kind;
        trace.point = point;
        trace.start = now;
        trace.length = Math.min(4.2, length);
        trace.color = color;
        trace.axis = direction.normalize();
        Vec3 n = trace.axis;
        trace.u = Math.abs(n.y) < 0.95 ? new Vec3(n.z, 0, -n.x).normalize() : new Vec3(0, -n.z, n.y).normalize();
        trace.v = n.cross(trace.u);
    }

    void draw(FieldState field, FieldRenderer.Output out, double now, double opacity, FieldSettings set, boolean still) {
        size = Math.min(size, Math.max(0, set.maxRipples()));
        while (size > 0 && now - traces[size - 1].start >= LIFE) {
            size--;
        }
        if (size == 0 || (field.mesh.flatHull && set.hullOutsideOnly()) || opacity <= 0 || set.effectIntensity() <= 0) {
            return;
        }
        boolean started = false;
        Vector3f eye = field.cam;
        for (int i = 0; i < size; i++) {
            Trace trace = traces[i];
            Vec3 p = trace.point;
            double age = (now - trace.start) / LIFE;
            if (!(age >= 0 && age < 1) || field.openSector(p.x, p.y, p.z) == 0) {
                continue;
            }
            double d = Math.sqrt(p.distanceToSqr(eye.x, eye.y, eye.z));
            double far = Math.min(set.lodFar(), set.lowGeometry() ? 48 : 72);
            if (!(d > 0.65 && d < far)) {
                continue;
            }
            double fade = Math.min(1, (d - 0.65) * 2) * Math.min(1, (far - d) / (far * 0.3));
            double gain = Math.min(1, opacity * set.effectIntensity() * field.additiveGain) * fade
                    * (1 - age * age) * (set.reducedFlashing() ? 0.42 : 1);
            if (!(gain > 0.01)) {
                continue;
            }
            if (!started) {
                out.begin(FieldRenderer.EDGE, true);
                started = true;
            }
            trace.emit(out, eye, still || set.reducedFlashing() ? 0.4 : 1 - (1 - age) * (1 - age),
                    gain, set.colorblind(), Math.max(1, d * 0.065));
        }
    }

    private static final class Trace {
        byte kind;
        Vec3 point, axis, u, v;
        double start, length;
        int color;

        void emit(FieldRenderer.Output out, Vector3f eye, double t, double gain, boolean accessible, double width) {
            int tint = accessible ? (kind == LEAK ? 0xFFAD29 : 0x58CFFF) : color;
            double reach = length * (0.32 + t * 0.68);
            if (kind != HIT) {
                double toward = (eye.x - point.x) * axis.x + (eye.y - point.y) * axis.y + (eye.z - point.z) * axis.z;
                double missSq = point.distanceToSqr(eye.x, eye.y, eye.z) - toward * toward;
                if (toward > 0 && missSq < 0.64) {
                    reach = Math.min(reach, Math.max(0, toward - Math.sqrt(0.64 - missSq)));
                }
            }
            if (kind == HIT || kind == REFLECT) {
                double radius = kind == HIT ? Math.min(0.92, length * 0.32) * (0.56 + 0.44 * t) : 0.38 + 0.18 * t;
                ring(out, eye, 0, radius, width * 0.041, tint, gain);
                if (kind == HIT) {
                    ring(out, eye, 0, radius * 0.67, width * 0.028, 0xFF8026, gain * 0.93);
                    return;
                }
                ring(out, eye, reach * 0.78, 0.24 - 0.1 * t, width * 0.026, tint, gain);
            }
            double sx = (eye.y - point.y) * axis.z - (eye.z - point.z) * axis.y;
            double sy = (eye.z - point.z) * axis.x - (eye.x - point.x) * axis.z;
            double sz = (eye.x - point.x) * axis.y - (eye.y - point.y) * axis.x;
            double norm = Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (norm < 1e-5 || reach < 0.1) {
                if (kind != REFLECT) {
                    ring(out, eye, 0, 0.25, 0.04, tint, gain);
                }
                return;
            }
            sx /= norm;
            sy /= norm;
            sz /= norm;
            int strokes = kind == LEAK ? 4 : kind == DEFLECT ? 2 : 1;
            for (int j = 0; j < strokes; j++) {
                double from = kind == LEAK ? reach * j * 0.25 : reach * t * 0.24;
                double to = kind == LEAK ? from + reach * 0.15 : reach * (1 - j * 0.21);
                double offset = kind == DEFLECT ? (j == 0 ? 0.095 : -0.095) : 0;
                double thick = width * (kind == REFLECT ? 0.065 : kind == LEAK ? 0.10 : 0.043);
                streak(out, from, to, sx, sy, sz, offset, thick * 2.4, tint, gain * 0.19);
                streak(out, from, to, sx, sy, sz, offset, thick, tint, gain);
            }
        }

        private void streak(FieldRenderer.Output out, double a, double b, double sx, double sy, double sz,
                            double offset, double width, int rgb, double gain) {
            double x = point.x + axis.x * a, y = point.y + axis.y * a, z = point.z + axis.z * a;
            double ex = point.x + axis.x * b, ey = point.y + axis.y * b, ez = point.z + axis.z * b;
            double l = offset - width, r = offset + width;
            double tail = kind == LEAK ? 0.75 : 0.15;
            vertex(out, x + sx * l, y + sy * l, z + sz * l, rgb, gain * tail);
            l = offset - width * 0.52;
            vertex(out, ex + sx * l, ey + sy * l, ez + sz * l, rgb, gain);
            double tip = offset + width * 0.52;
            vertex(out, ex + sx * tip, ey + sy * tip, ez + sz * tip, rgb, gain);
            vertex(out, x + sx * r, y + sy * r, z + sz * r, rgb, gain * tail);
        }

        private void ring(FieldRenderer.Output out, Vector3f eye, double along, double radius, double width, int rgb, double gain) {
            boolean front = (eye.x - point.x) * axis.x + (eye.y - point.y) * axis.y + (eye.z - point.z) * axis.z >= along;
            double inner = radius - Math.min(width, radius * 0.28);
            double outer = radius + Math.min(width, radius * 0.28);
            for (int i = 0; i < 6; i++) {
                int a = front ? i : i + 1, b = front ? i + 1 : i;
                corner(out, a, b, along, inner, rgb, gain * 0.44);
                corner(out, a, b, along, outer, rgb, gain);
                corner(out, b, a, along, outer, rgb, gain);
                corner(out, b, a, along, inner, rgb, gain * 0.44);
            }
        }

        private void corner(FieldRenderer.Output out, int i, int j, double along, double r, int rgb, double gain) {
            double a = r * (X[i] * 0.86 + X[j] * 0.14);
            double b = r * (Y[i] * 0.86 + Y[j] * 0.14);
            vertex(out, point.x + axis.x * along + u.x * a + v.x * b, point.y + axis.y * along + u.y * a + v.y * b,
                    point.z + axis.z * along + u.z * a + v.z * b, rgb, gain);
        }

        private void vertex(FieldRenderer.Output out, double x, double y, double z, int rgb, double gain) {
            out.vertex((float) x, (float) y, (float) z, (int) ((rgb >> 16 & 255) * gain),
                    (int) ((rgb >> 8 & 255) * gain), (int) ((rgb & 255) * gain), (int) (gain * 255),
                    0.5f, 0.5f, (float) axis.x, (float) axis.y, (float) axis.z);
        }
    }
}
