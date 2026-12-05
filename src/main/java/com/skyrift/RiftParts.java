package com.skyrift;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Peças desenhadas pelo renderizador: olho, braços mecânicos e tentáculo. */
public class RiftParts {
    private RiftParts() {}

    // ================= olho =================
    public static void eye(VertexConsumer vc, Matrix4f m, float ir, float open, float a, boolean MECH) {
        if (open < 0.2f) {
            ellipse(vc, m, -0.08f, 0f, 0f, ir * 1.1f, ir * 0.06f, 20, 0.25f, 0.27f, 0.33f, a);
            return;
        }
        float rz = ir * open;
        if (MECH) {
            ellipse(vc, m, -0.10f, 0f, 0f, ir, rz, 28, 0.30f, 0.03f, 0.03f, a);
            ellipse(vc, m, -0.12f, 0f, 0f, ir * 0.78f, rz * 0.78f, 28, 0.95f, 0.12f, 0.08f, a);
            ellipse(vc, m, -0.14f, 0f, 0f, ir * 0.60f, rz * 0.60f, 28, 0.45f, 0.04f, 0.04f, a);
        } else {
            ellipse(vc, m, -0.10f, 0f, 0f, ir, rz, 28, 0.10f, 0.22f, 0.45f, a);
            ellipse(vc, m, -0.12f, 0f, 0f, ir * 0.78f, rz * 0.78f, 28, 0.30f, 0.55f, 0.85f, a);
            ellipse(vc, m, -0.14f, 0f, 0f, ir * 0.60f, rz * 0.60f, 28, 0.10f, 0.24f, 0.50f, a);
        }
        ellipse(vc, m, -0.16f, 0f, 0f, ir * 0.38f, rz * 0.38f, 20, 0.01f, 0.01f, 0.03f, a);
        ellipse(vc, m, -0.18f, -ir * 0.2f, -rz * 0.2f, ir * 0.09f, rz * 0.09f, 12, 0.9f, 0.95f, 1f, a);
    }

    private static void ellipse(VertexConsumer vc, Matrix4f m, float y, float cx, float cz, float rx, float rz,
                         int n, float r, float g, float b, float a) {
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            quad(vc, m, r, g, b, a, cx, y, cz,
                    cx + Mth.cos(a0) * rx, y, cz + Mth.sin(a0) * rz,
                    cx + Mth.cos(a1) * rx, y, cz + Mth.sin(a1) * rz,
                    cx + Mth.cos(a1) * rx, y, cz + Mth.sin(a1) * rz);
        }
    }

    // ================= braços mecânicos =================
    public static void mechArms(VertexConsumer vc, Matrix4f m, float t, float botY, float voidR,
                          float alpha, long seed, boolean glow) {
        if (alpha <= 0.01f || botY > -20f) return;
        int arms = 4;
        int n = Math.max(3, (int) Math.ceil(-botY / 60f));
        float w0 = Math.max(2.2f, voidR * 0.12f);
        for (int a = 0; a < arms; a++) {
            float th = a * Mth.PI * 0.5f + 0.5f;
            float cx = Mth.cos(th), cz = Mth.sin(th);
            float px = -cz, pz = cx;
            float rb = voidR * 0.3f;
            float tipR = voidR * 0.9f + 6f;
            float ph = a * 1.7f;
            float[][] pts = new float[n + 1][3];
            for (int i = 0; i <= n; i++) {
                float s = i / (float) n;
                float bulge = voidR * 0.9f * Mth.sin(s * Mth.PI) * (i % 2 == 0 ? 1f : 0.55f);
                float rad = rb + (tipR - rb) * s + bulge;
                float zig = voidR * 0.35f * Mth.sin(s * 5f + ph + t * 0.02f);
                pts[i][0] = cx * rad + px * zig;
                pts[i][1] = botY * s;
                pts[i][2] = cz * rad + pz * zig;
            }
            for (int i = 0; i < n; i++) {
                link(vc, m, pts[i], pts[i + 1], w0 * (1f - 0.25f * i / (float) n), a * 13 + i, t, alpha, glow);
            }
            for (int i = 0; i <= n; i++) {
                float jw = w0 * 0.75f;
                if (!glow) {
                    cube(vc, m, pts[i][0], pts[i][1], pts[i][2], jw, 0.16f, 0.17f, 0.20f, 0.98f * alpha);
                } else {
                    float fl = 0.75f + 0.25f * Mth.sin(t * 0.3f + i + a);
                    cube(vc, m, pts[i][0], pts[i][1], pts[i][2], jw * 0.45f, 1f, 0.08f, 0.05f, 0.95f * alpha * fl);
                    cube(vc, m, pts[i][0], pts[i][1], pts[i][2], jw * 1.4f, 1f, 0.05f, 0.03f, 0.12f * alpha * fl);
                }
            }
            float[] tip = pts[n];
            for (int k = 0; k < 3; k++) {
                float ang = k * Mth.TWO_PI / 3f + t * 0.01f;
                float dx = Mth.cos(ang) * 0.5f, dz = Mth.sin(ang) * 0.5f, dy = -1f;
                float l = Mth.sqrt(dx * dx + dy * dy + dz * dz);
                float[] end = {tip[0] + dx / l * 18f, tip[1] + dy / l * 18f, tip[2] + dz / l * 18f};
                link(vc, m, tip, end, w0 * 0.35f, a * 31 + k, t, alpha, glow);
            }
        }
    }

    private static void link(VertexConsumer vc, Matrix4f m, float[] p, float[] q, float w, int id,
                      float t, float alpha, boolean glow) {
        float dx = q[0] - p[0], dy = q[1] - p[1], dz = q[2] - p[2];
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-3f) return;
        dx /= len;
        dy /= len;
        dz /= len;
        float rx = Math.abs(dy) > 0.9f ? 1f : 0f, ry = Math.abs(dy) > 0.9f ? 0f : 1f;
        float ux = -dz * ry, uy = dz * rx, uz = dx * ry - dy * rx;
        float ul = Mth.sqrt(ux * ux + uy * uy + uz * uz);
        if (ul < 1e-4f) return;
        float[] u = {ux / ul, uy / ul, uz / ul};
        float[] v = {dy * u[2] - dz * u[1], dz * u[0] - dx * u[2], dx * u[1] - dy * u[0]};
        if (!glow) {
            float tone = 0.9f + 0.2f * hash(id * 97 + 5);
            box(vc, m, p, q, u, v, w, w, 0.33f * tone, 0.35f * tone, 0.40f * tone, 0.98f * alpha);
            box(vc, m, lerp3(p, q, 0f), lerp3(p, q, 0.08f), u, v, w * 1.14f, w * 1.14f, 0.15f, 0.16f, 0.19f, 0.98f * alpha);
            box(vc, m, lerp3(p, q, 0.92f), lerp3(p, q, 1f), u, v, w * 1.14f, w * 1.14f, 0.15f, 0.16f, 0.19f, 0.98f * alpha);
            float[] po = {p[0] + u[0] * w * 1.9f, p[1] + u[1] * w * 1.9f, p[2] + u[2] * w * 1.9f};
            float[] qo = {q[0] + u[0] * w * 1.9f, q[1] + u[1] * w * 1.9f, q[2] + u[2] * w * 1.9f};
            box(vc, m, lerp3(po, qo, 0.15f), lerp3(po, qo, 0.85f), u, v, w * 0.25f, w * 0.25f, 0.62f, 0.64f, 0.68f, 0.98f * alpha);
        } else {
            float fl = 0.75f + 0.25f * Mth.sin(t * 0.25f + id);
            float[] a0 = lerp3(p, q, 0.12f), a1 = lerp3(p, q, 0.88f);
            for (int side = -1; side <= 1; side += 2) {
                float off = w * 1.03f * side;
                float sw = w * 0.18f;
                quad(vc, m, 1f, 0.10f, 0.08f, 0.9f * alpha * fl,
                        a0[0] + v[0] * off + u[0] * sw, a0[1] + v[1] * off + u[1] * sw, a0[2] + v[2] * off + u[2] * sw,
                        a0[0] + v[0] * off - u[0] * sw, a0[1] + v[1] * off - u[1] * sw, a0[2] + v[2] * off - u[2] * sw,
                        a1[0] + v[0] * off - u[0] * sw, a1[1] + v[1] * off - u[1] * sw, a1[2] + v[2] * off - u[2] * sw,
                        a1[0] + v[0] * off + u[0] * sw, a1[1] + v[1] * off + u[1] * sw, a1[2] + v[2] * off + u[2] * sw);
                float sw2 = w * 0.5f;
                quad(vc, m, 1f, 0.05f, 0.03f, 0.10f * alpha * fl,
                        a0[0] + v[0] * off + u[0] * sw2, a0[1] + v[1] * off + u[1] * sw2, a0[2] + v[2] * off + u[2] * sw2,
                        a0[0] + v[0] * off - u[0] * sw2, a0[1] + v[1] * off - u[1] * sw2, a0[2] + v[2] * off - u[2] * sw2,
                        a1[0] + v[0] * off - u[0] * sw2, a1[1] + v[1] * off - u[1] * sw2, a1[2] + v[2] * off - u[2] * sw2,
                        a1[0] + v[0] * off + u[0] * sw2, a1[1] + v[1] * off + u[1] * sw2, a1[2] + v[2] * off + u[2] * sw2);
            }
        }
    }

    private static void box(VertexConsumer vc, Matrix4f m, float[] p, float[] q, float[] u, float[] v,
                     float wu, float wv, float r, float g, float b, float a) {
        float[][] off = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
        float[][] P = new float[4][3], Q = new float[4][3];
        for (int i = 0; i < 4; i++) {
            for (int k = 0; k < 3; k++) {
                float o = u[k] * wu * off[i][0] + v[k] * wv * off[i][1];
                P[i][k] = p[k] + o;
                Q[i][k] = q[k] + o;
            }
        }
        float[] shade = {0.9f, 0.65f, 0.45f, 0.75f};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            float s = shade[i];
            quad(vc, m, r * s, g * s, b * s, a,
                    P[i][0], P[i][1], P[i][2], P[j][0], P[j][1], P[j][2],
                    Q[j][0], Q[j][1], Q[j][2], Q[i][0], Q[i][1], Q[i][2]);
        }
    }

    private static void cube(VertexConsumer vc, Matrix4f m, float cx, float cy, float cz, float h,
                      float r, float g, float b, float a) {
        float[] p = {cx, cy - h, cz}, q = {cx, cy + h, cz};
        float[] u = {1f, 0f, 0f}, v = {0f, 0f, 1f};
        box(vc, m, p, q, u, v, h, h, r, g, b, a);
        quad(vc, m, r, g, b, a, cx - h, cy + h, cz - h, cx + h, cy + h, cz - h, cx + h, cy + h, cz + h, cx - h, cy + h, cz + h);
        quad(vc, m, r * 0.5f, g * 0.5f, b * 0.5f, a, cx - h, cy - h, cz - h, cx + h, cy - h, cz - h, cx + h, cy - h, cz + h, cx - h, cy - h, cz + h);
    }

    private static float[] lerp3(float[] a, float[] b, float f) {
        return new float[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
    }

    // ================= tentáculo escuro =================
    public static void tentacle(VertexConsumer vc, Matrix4f m, float t, float botY, float rad, float alpha, long seed) {
        if (alpha <= 0.01f) return;
        int seg = Math.max(8, (int) (-botY / 8f));
        int slices = 22;
        float[] cxs = new float[seg + 1], czs = new float[seg + 1], rs = new float[seg + 1];
        for (int i = 0; i <= seg; i++) {
            float y = botY * i / seg;
            float d = -y;
            float sf = Mth.clamp(d / 110f, 0f, 1f);
            cxs[i] = sf * 9f * Mth.sin(y * 0.05f + t * 0.07f);
            czs[i] = sf * 9f * Mth.cos(y * 0.043f + t * 0.06f);
            float r = rad * (0.55f + 0.45f * Mth.clamp(d / 40f, 0f, 1f)) * (1f + 0.18f * Mth.sin(y * 0.11f - t * 0.12f));
            r *= Mth.clamp((y - botY) / 24f, 0.15f, 1f);
            rs[i] = r;
        }
        int sb = (int) (seed & 255L);
        for (int i = 0; i < seg; i++) {
            for (int k = 0; k < slices; k++) {
                float a0 = k * Mth.TWO_PI / slices + i * 0.1f;
                float a1 = (k + 1) * Mth.TWO_PI / slices + i * 0.1f;
                float y0 = botY * i / seg, y1 = botY * (i + 1) / seg;
                float h = hash(i * 31 + k * 17 + sb);
                float shade = 0.55f + 0.45f * Mth.cos((a0 + a1) * 0.5f - 0.8f);
                float cr, cg, cb;
                if (h > 0.82f) {
                    cr = 0.12f;
                    cg = 0.10f;
                    cb = 0.16f;
                } else {
                    float v = (0.8f + 0.3f * h) * shade;
                    cr = 0.50f * v;
                    cg = 0.47f * v;
                    cb = 0.60f * v;
                }
                quad(vc, m, cr, cg, cb, alpha,
                        cxs[i] + Mth.cos(a0) * rs[i], y0, czs[i] + Mth.sin(a0) * rs[i],
                        cxs[i] + Mth.cos(a1) * rs[i], y0, czs[i] + Mth.sin(a1) * rs[i],
                        cxs[i + 1] + Mth.cos(a1) * rs[i + 1], y1, czs[i + 1] + Mth.sin(a1) * rs[i + 1],
                        cxs[i + 1] + Mth.cos(a0) * rs[i + 1], y1, czs[i + 1] + Mth.sin(a0) * rs[i + 1]);
            }
        }
    }

    private static float hash(int a) {
        a = (a ^ 61) ^ (a >>> 16);
        a *= 9;
        a ^= a >>> 4;
        a *= 0x27d4eb2d;
        a ^= a >>> 15;
        return (a & 0xFFFF) / 65535f;
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float r, float g, float b, float a, float... p) {
        for (int i = 0; i < 4; i++) vert(vc, m, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], r, g, b, a);
        for (int i = 3; i >= 0; i--) vert(vc, m, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], r, g, b, a);
    }

    private static void vert(VertexConsumer vc, Matrix4f m, float x, float y, float z,
                             float r, float g, float b, float a) {
        vc.vertex(m, x, y, z).color(r, g, b, a).endVertex();
    }
    }
