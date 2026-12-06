package com.skyrift;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Braço mecânico gigante: aço com sombreamento, pistões, parafusos, articulações e luzes. */
public class MechArm {
    private MechArm() {}

    private static float camX, camY, camZ;

    private static final float[] STEEL = {0.64f, 0.67f, 0.72f};
    private static final float[] PLATE = {0.80f, 0.82f, 0.86f};
    private static final float[] DARK = {0.17f, 0.18f, 0.21f};
    private static final float[] L1 = norm3(0.40f, 0.80f, 0.45f);
    private static final float[] L2 = norm3(-0.60f, -0.30f, -0.50f);

    private static float[] norm3(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / l, y / l, z / l};
    }

    public static void draw(VertexConsumer vc, Matrix4f m, float t, float botY, float voidR, float alpha,
                            boolean glow, float cx, float cy, float cz) {
        if (alpha <= 0.01f || botY > -40f) return;
        camX = cx;
        camY = cy;
        camZ = cz;
        float R = Math.max(10f, voidR * 0.5f);
        float handLen = R * 3.4f;
        float wy = Math.min(-60f, botY + handLen * 0.75f);
        float[] S = {0f, 0f, 0f};
        float[] E = {R * 2.6f * Mth.sin(t * 0.012f + 0.6f), wy * 0.5f, R * 1.8f * Mth.cos(t * 0.010f + 0.3f)};
        float[] W = {R * 0.5f * Mth.sin(t * 0.015f), wy, R * 0.4f * Mth.cos(t * 0.013f)};
        float[] P = {W[0], W[1] - handLen * 0.45f, W[2]};
        if (glow) glowParts(vc, m, t, R, S, E, W, P, alpha);
        else steelParts(vc, m, t, R, S, E, W, P, alpha);
    }

    // ================= aço =================
    private static void steelParts(VertexConsumer vc, Matrix4f m, float t, float R,
                                   float[] S, float[] E, float[] W, float[] P, float alpha) {
        // braço superior
        tube(vc, m, S, E, R, R * 0.85f, 10, STEEL, 0.8f, alpha);
        collar(vc, m, S, E, 0.18f, R, R * 0.85f, 10, alpha);
        collar(vc, m, S, E, 0.45f, R, R * 0.85f, 10, alpha);
        collar(vc, m, S, E, 0.72f, R, R * 0.85f, 10, alpha);
        piston(vc, m, S, E, R, 1.25f, alpha);
        piston(vc, m, S, E, R, -1.25f, alpha);
        // antebraço com carcaça de placas
        tube(vc, m, E, W, R * 0.9f, R * 0.68f, 8, STEEL, 0.8f, alpha);
        tube(vc, m, lerp3(E, W, 0.12f), lerp3(E, W, 0.72f), R * 0.99f, R * 0.79f, 8, PLATE, 0.9f, alpha);
        collar(vc, m, E, W, 0.10f, R * 0.9f, R * 0.68f, 8, alpha);
        collar(vc, m, E, W, 0.76f, R * 0.9f, R * 0.68f, 8, alpha);
        piston(vc, m, E, W, R * 0.9f, 1.1f, alpha);
        piston(vc, m, E, W, R * 0.9f, -1.1f, alpha);
        // ombro, cotovelo e pulso
        sphere(vc, m, S, R * 1.9f, 8, 12, DARK, 0.5f, alpha);
        sphere(vc, m, E, R * 1.2f, 8, 12, DARK, 0.5f, alpha);
        float[] ax = cross3(dir3(S, E), dir3(E, W));
        if (len3(ax) < 1e-3f) ax = frame(S, E)[0];
        else ax = norm3(ax[0], ax[1], ax[2]);
        float[] a0 = {E[0] - ax[0] * R * 1.5f, E[1] - ax[1] * R * 1.5f, E[2] - ax[2] * R * 1.5f};
        float[] a1 = {E[0] + ax[0] * R * 1.5f, E[1] + ax[1] * R * 1.5f, E[2] + ax[2] * R * 1.5f};
        tube(vc, m, a0, a1, R * 0.62f, R * 0.62f, 12, STEEL, 0.9f, alpha);
        float[] b0 = {E[0] - ax[0] * R * 1.72f, E[1] - ax[1] * R * 1.72f, E[2] - ax[2] * R * 1.72f};
        float[] b1 = {E[0] + ax[0] * R * 1.72f, E[1] + ax[1] * R * 1.72f, E[2] + ax[2] * R * 1.72f};
        tube(vc, m, a0, b0, R * 0.78f, R * 0.78f, 12, DARK, 0.5f, alpha);
        tube(vc, m, a1, b1, R * 0.78f, R * 0.78f, 12, DARK, 0.5f, alpha);
        sphere(vc, m, W, R * 0.8f, 8, 12, DARK, 0.5f, alpha);
        // mão
        tube(vc, m, W, P, R * 0.72f, R * 0.8f, 8, STEEL, 0.8f, alpha);
        fingers(vc, m, t, R, P, false, alpha);
    }

    /** Dedos articulados (modo aço ou modo luz). */
    private static void fingers(VertexConsumer vc, Matrix4f m, float t, float R, float[] P,
                                boolean glow, float alpha) {
        for (int k = 0; k < 5; k++) {
            float ang = k * Mth.TWO_PI / 5f + 0.3f + t * 0.008f;
            float rx = Mth.cos(ang), rz = Mth.sin(ang);
            float spread = 0.45f + 0.12f * Mth.sin(t * 0.05f + k);
            float[] f0 = {P[0] + rx * R * 0.62f, P[1], P[2] + rz * R * 0.62f};
            float[] d1 = norm3(rx * spread, -1f, rz * spread);
            float[] f1 = {f0[0] + d1[0] * R * 0.95f, f0[1] + d1[1] * R * 0.95f, f0[2] + d1[2] * R * 0.95f};
            float[] d2 = norm3(-rx * 0.4f, -1f, -rz * 0.4f);
            float[] f2 = {f1[0] + d2[0] * R * 0.85f, f1[1] + d2[1] * R * 0.85f, f1[2] + d2[2] * R * 0.85f};
            float[] d3 = norm3(-rx * 0.9f, -1f, -rz * 0.9f);
            float[] f3 = {f2[0] + d3[0] * R * 0.75f, f2[1] + d3[1] * R * 0.75f, f2[2] + d3[2] * R * 0.75f};
            if (!glow) {
                tube(vc, m, f0, f1, R * 0.22f, R * 0.19f, 8, STEEL, 0.8f, alpha);
                tube(vc, m, f1, f2, R * 0.19f, R * 0.16f, 8, STEEL, 0.8f, alpha);
                tube(vc, m, f2, f3, R * 0.16f, R * 0.015f, 6, PLATE, 1.0f, alpha);
                sphere(vc, m, f0, R * 0.23f, 5, 8, DARK, 0.5f, alpha);
                sphere(vc, m, f1, R * 0.20f, 5, 8, DARK, 0.5f, alpha);
                sphere(vc, m, f2, R * 0.17f, 5, 8, DARK, 0.5f, alpha);
            } else {
                float fl = 0.7f + 0.3f * Mth.sin(t * 0.35f + k * 2f);
                sphereFlat(vc, m, f1, R * 0.10f, 4, 6, 1f, 0.3f, 0.08f, 0.95f * alpha * fl);
                sphereFlat(vc, m, f3, R * 0.14f, 4, 6, 1f, 0.3f, 0.08f, 0.95f * alpha * fl);
                sphereFlat(vc, m, f3, R * 0.5f, 4, 6, 1f, 0.2f, 0.05f, 0.12f * alpha * fl);
            }
        }
    }

    // ================= luzes =================
    private static void glowParts(VertexConsumer vc, Matrix4f m, float t, float R,
                                  float[] S, float[] E, float[] W, float[] P, float alpha) {
        float fl = 0.75f + 0.25f * Mth.sin(t * 0.3f);
        for (int s = 0; s < 2; s++) {
            float th = 0.8f + s * Mth.PI;
            strip(vc, m, S, E, R, R * 0.85f, th, 0.07f, 0.1f, 0.9f, 1f, 0.28f, 0.08f, 0.9f * alpha * fl);
            strip(vc, m, S, E, R, R * 0.85f, th, 0.22f, 0.1f, 0.9f, 1f, 0.2f, 0.05f, 0.10f * alpha * fl);
            float th2 = 2.0f + s * Mth.PI;
            strip(vc, m, E, W, R * 0.9f, R * 0.68f, th2, 0.08f, 0.1f, 0.9f, 1f, 0.28f, 0.08f, 0.9f * alpha * fl);
            strip(vc, m, E, W, R * 0.9f, R * 0.68f, th2, 0.25f, 0.1f, 0.9f, 1f, 0.2f, 0.05f, 0.10f * alpha * fl);
        }
        float[][] pts = {S, E, W};
        float[] rad = {R * 0.5f, R * 0.4f, R * 0.3f};
        for (int i = 0; i < 3; i++) {
            sphereFlat(vc, m, pts[i], rad[i], 5, 8, 1f, 0.28f, 0.06f, 0.95f * alpha * fl);
            sphereFlat(vc, m, pts[i], rad[i] * 2.4f, 5, 8, 1f, 0.2f, 0.04f, 0.10f * alpha * fl);
        }
        fingers(vc, m, t, R, P, true, alpha);
    }

    private static void strip(VertexConsumer vc, Matrix4f m, float[] p, float[] q, float r0, float r1,
                              float theta, float half, float f0, float f1,
                              float cr, float cg, float cb, float a) {
        float[][] fr = frame(p, q);
        float[] u = fr[0], v = fr[1];
        float[][] c = new float[4][];
        float[] fs = {f0, f0, f1, f1};
        float[] as = {theta - half, theta + half, theta + half, theta - half};
        for (int i = 0; i < 4; i++) {
            float f = fs[i];
            float r = (r0 + (r1 - r0) * f) * 1.03f;
            float cs = Mth.cos(as[i]), sn = Mth.sin(as[i]);
            float[] ctr = lerp3(p, q, f);
            c[i] = new float[]{ctr[0] + (u[0] * cs + v[0] * sn) * r, ctr[1] + (u[1] * cs + v[1] * sn) * r,
                    ctr[2] + (u[2] * cs + v[2] * sn) * r};
        }
        flatQuad(vc, m, c[0], c[1], c[2], c[3], cr, cg, cb, a);
    }

    // ================= peças =================
    private static void collar(VertexConsumer vc, Matrix4f m, float[] A, float[] B, float f,
                               float rA, float rB, int sides, float alpha) {
        float r = (rA + (rB - rA) * f) * 1.14f;
        float[] p = lerp3(A, B, f - 0.025f), q = lerp3(A, B, f + 0.025f);
        tube(vc, m, p, q, r, r, sides, DARK, 0.5f, alpha);
        float[][] fr = frame(A, B);
        float[] c = lerp3(A, B, f);
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.TWO_PI / 8f;
            float cs = Mth.cos(a), sn = Mth.sin(a);
            float[] pos = {c[0] + (fr[0][0] * cs + fr[1][0] * sn) * r * 1.02f,
                    c[1] + (fr[0][1] * cs + fr[1][1] * sn) * r * 1.02f,
                    c[2] + (fr[0][2] * cs + fr[1][2] * sn) * r * 1.02f};
            sphere(vc, m, pos, r * 0.07f, 3, 6, PLATE, 1.0f, alpha);
        }
    }

    private static void piston(VertexConsumer vc, Matrix4f m, float[] A, float[] B, float R,
                               float off, float alpha) {
        float[][] fr = frame(A, B);
        float[] o = {fr[0][0] * R * off, fr[0][1] * R * off, fr[0][2] * R * off};
        float[] p0 = add3(lerp3(A, B, 0.12f), o), p1 = add3(lerp3(A, B, 0.58f), o), p2 = add3(lerp3(A, B, 0.88f), o);
        tube(vc, m, p0, p1, R * 0.13f, R * 0.13f, 8, DARK, 0.6f, alpha);
        tube(vc, m, p1, p2, R * 0.07f, R * 0.07f, 8, PLATE, 1.0f, alpha);
        sphere(vc, m, p0, R * 0.16f, 4, 8, DARK, 0.5f, alpha);
        sphere(vc, m, p2, R * 0.12f, 4, 8, DARK, 0.5f, alpha);
    }

    private static void tube(VertexConsumer vc, Matrix4f m, float[] p, float[] q, float r0, float r1,
                             int sides, float[] base, float metal, float alpha) {
        float[] d = dir3(p, q);
        float len = len3(sub3(q, p));
        if (len < 1e-3f) return;
        float[][] fr = frame(p, q);
        float tilt = (r0 - r1) / len;
        float[][] rp = new float[sides + 1][], rq = new float[sides + 1][];
        for (int i = 0; i <= sides; i++) {
            float a = i * Mth.TWO_PI / sides;
            float cs = Mth.cos(a), sn = Mth.sin(a);
            float nx = fr[0][0] * cs + fr[1][0] * sn, ny = fr[0][1] * cs + fr[1][1] * sn, nz = fr[0][2] * cs + fr[1][2] * sn;
            float tx = nx + d[0] * tilt, ty = ny + d[1] * tilt, tz = nz + d[2] * tilt;
            rp[i] = vtx(p[0] + nx * r0, p[1] + ny * r0, p[2] + nz * r0, tx, ty, tz, base, metal);
            rq[i] = vtx(q[0] + nx * r1, q[1] + ny * r1, q[2] + nz * r1, tx, ty, tz, base, metal);
        }
        for (int i = 0; i < sides; i++) quadV(vc, m, rp[i], rp[i + 1], rq[i + 1], rq[i], alpha);
        float[] nd = {-d[0], -d[1], -d[2]};
        float[] c0 = vtx(p[0], p[1], p[2], nd[0], nd[1], nd[2], base, metal);
        float[] c1 = vtx(q[0], q[1], q[2], d[0], d[1], d[2], base, metal);
        for (int i = 0; i < sides; i++) {
            float a0 = i * Mth.TWO_PI / sides, a1 = (i + 1) * Mth.TWO_PI / sides;
            float[] e0 = capV(p, fr, a0, r0, nd, base, metal), e1 = capV(p, fr, a1, r0, nd, base, metal);
            quadV(vc, m, c0, e0, e1, e1, alpha);
            float[] g0 = capV(q, fr, a0, r1, d, base, metal), g1 = capV(q, fr, a1, r1, d, base, metal);
            quadV(vc, m, c1, g0, g1, g1, alpha);
        }
    }

    private static float[] capV(float[] c, float[][] fr, float a, float r, float[] n, float[] base, float metal) {
        float cs = Mth.cos(a), sn = Mth.sin(a);
        return vtx(c[0] + (fr[0][0] * cs + fr[1][0] * sn) * r, c[1] + (fr[0][1] * cs + fr[1][1] * sn) * r,
                c[2] + (fr[0][2] * cs + fr[1][2] * sn) * r, n[0], n[1], n[2], base, metal);
    }

    private static void sphere(VertexConsumer vc, Matrix4f m, float[] c, float r, int lat, int lon,
                               float[] base, float metal, float alpha) {
        for (int i = 0; i < lat; i++) {
            float t0 = Mth.PI * i / lat, t1 = Mth.PI * (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                float p0 = Mth.TWO_PI * j / lon, p1 = Mth.TWO_PI * (j + 1) / lon;
                quadV(vc, m, sv(c, r, t0, p0, base, metal), sv(c, r, t0, p1, base, metal),
                        sv(c, r, t1, p1, base, metal), sv(c, r, t1, p0, base, metal), alpha);
            }
        }
    }

    private static float[] sv(float[] c, float r, float th, float ph, float[] base, float metal) {
        float nx = Mth.sin(th) * Mth.cos(ph), ny = Mth.cos(th), nz = Mth.sin(th) * Mth.sin(ph);
        return vtx(c[0] + nx * r, c[1] + ny * r, c[2] + nz * r, nx, ny, nz, base, metal);
    }

    private static void sphereFlat(VertexConsumer vc, Matrix4f m, float[] c, float r, int lat, int lon,
                                   float cr, float cg, float cb, float a) {
        for (int i = 0; i < lat; i++) {
            float t0 = Mth.PI * i / lat, t1 = Mth.PI * (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                float p0 = Mth.TWO_PI * j / lon, p1 = Mth.TWO_PI * (j + 1) / lon;
                flatQuad(vc, m, sp(c, r, t0, p0), sp(c, r, t0, p1), sp(c, r, t1, p1), sp(c, r, t1, p0), cr, cg, cb, a);
            }
        }
    }

    private static float[] sp(float[] c, float r, float th, float ph) {
        return new float[]{c[0] + Mth.sin(th) * Mth.cos(ph) * r, c[1] + Mth.cos(th) * r, c[2] + Mth.sin(th) * Mth.sin(ph) * r};
    }

    // ================= iluminação =================
    private static float[] vtx(float x, float y, float z, float nx, float ny, float nz, float[] base, float metal) {
        float nl = Mth.sqrt(nx * nx + ny * ny + nz * nz);
        if (nl > 1e-6f) {
            nx /= nl;
            ny /= nl;
            nz /= nl;
        }
        float k1 = Math.max(0f, nx * L1[0] + ny * L1[1] + nz * L1[2]);
        float k2 = Math.max(0f, nx * L2[0] + ny * L2[1] + nz * L2[2]);
        float vx = camX - x, vy = camY - y, vz = camZ - z;
        float vl = Mth.sqrt(vx * vx + vy * vy + vz * vz) + 1e-6f;
        vx /= vl;
        vy /= vl;
        vz /= vl;
        float hx = L1[0] + vx, hy = L1[1] + vy, hz = L1[2] + vz;
        float hl = Mth.sqrt(hx * hx + hy * hy + hz * hz) + 1e-6f;
        float nh = Math.max(0f, (nx * hx + ny * hy + nz * hz) / hl);
        float spec = (float) Math.pow(nh, 36.0) * metal * 0.8f;
        float env = Math.max(0f, ny) * 0.22f * metal;
        float lit = 0.28f + 0.80f * k1 + 0.22f * k2 + env * 0.6f;
        return new float[]{x, y, z,
                Math.min(1f, base[0] * lit + spec),
                Math.min(1f, base[1] * lit + spec + env * 0.10f),
                Math.min(1f, base[2] * lit + spec + env * 0.25f)};
    }

    private static void quadV(VertexConsumer vc, Matrix4f m, float[] a, float[] b, float[] c, float[] d, float alpha) {
        emit(vc, m, a, alpha);
        emit(vc, m, b, alpha);
        emit(vc, m, c, alpha);
        emit(vc, m, d, alpha);
        emit(vc, m, d, alpha);
        emit(vc, m, c, alpha);
        emit(vc, m, b, alpha);
        emit(vc, m, a, alpha);
    }

    private static void emit(VertexConsumer vc, Matrix4f m, float[] v, float alpha) {
        vc.vertex(m, v[0], v[1], v[2]).color(v[3], v[4], v[5], 0.98f * alpha).endVertex();
    }

    private static void flatQuad(VertexConsumer vc, Matrix4f m, float[] a, float[] b, float[] c, float[] d,
                                 float r, float g, float bl, float al) {
        float[][] v = {a, b, c, d, d, c, b, a};
        for (float[] p : v) vc.vertex(m, p[0], p[1], p[2]).color(r, g, bl, al).endVertex();
    }

    // ================= vetores =================
    private static float[][] frame(float[] p, float[] q) {
        float[] d = dir3(p, q);
        float rx = Math.abs(d[1]) > 0.9f ? 1f : 0f, ry = Math.abs(d[1]) > 0.9f ? 0f : 1f;
        float ux = -d[2] * ry, uy = d[2] * rx, uz = d[0] * ry - d[1] * rx;
        float ul = Mth.sqrt(ux * ux + uy * uy + uz * uz);
        if (ul < 1e-6f) ul = 1f;
        float[] u = {ux / ul, uy / ul, uz / ul};
        float[] v = {d[1] * u[2] - d[2] * u[1], d[2] * u[0] - d[0] * u[2], d[0] * u[1] - d[1] * u[0]};
        return new float[][]{u, v};
    }

    private static float[] dir3(float[] p, float[] q) {
        float x = q[0] - p[0], y = q[1] - p[1], z = q[2] - p[2];
        float l = Mth.sqrt(x * x + y * y + z * z);
        if (l < 1e-6f) return new float[]{0f, -1f, 0f};
        return new float[]{x / l, y / l, z / l};
    }

    private static float[] cross3(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static float len3(float[] a) {
        return Mth.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
    }

    private static float[] sub3(float[] a, float[] b) {
        return new float[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static float[] add3(float[] a, float[] b) {
        return new float[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }

    private static float[] lerp3(float[] a, float[] b, float f) {
        return new float[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
    }
             }
