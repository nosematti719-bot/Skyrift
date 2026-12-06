package com.skyrift;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.Random;

/** A cúpula de vidro do céu: teia de rachaduras e placas que se soltam e caem. */
public class GlassDome {
    private GlassDome() {}

    public static final int J = 22;
    public static final int K = 48;
    public static final float PHI_MAX = 3.0f;

    // centro e raio da esfera (espaço da entidade), definidos em grid()
    private static float ccx, ccy, ccz, sphR = 350f;

    // ================= cúpula de vidro rachada =================
    /** Esfera de vidro ao redor da câmera c, com o polo apontando para dir (e1, e2 = eixos do plano). */
    public static float[][][] grid(long seed, float[] c, float[] dir, float[] e1, float[] e2, float rad) {
        ccx = c[0];
        ccy = c[1];
        ccz = c[2];
        sphR = rad;
        Random rnd = new Random(seed);
        float[][][] g = new float[J + 1][K][4];
        for (int j = 0; j <= J; j++) {
            float p0 = PHI_MAX * (float) Math.pow(j / (float) J, 1.4);
            float p1 = PHI_MAX * (float) Math.pow(Math.min(j + 1, J) / (float) J, 1.4);
            float step = Math.max(p1 - p0, PHI_MAX * 0.03f);
            for (int k = 0; k < K; k++) {
                float jp = (rnd.nextFloat() - 0.5f) * 0.9f * step;
                float jt = (rnd.nextFloat() - 0.5f) * 0.9f;
                float phi = j == 0 ? 0f : p0 + jp;
                float th = (k + (j == 0 ? 0f : jt)) * Mth.TWO_PI / K;
                float sp = Mth.sin(phi) * rad, cp = Mth.cos(phi) * rad;
                float ct = Mth.cos(th), st = Mth.sin(th);
                g[j][k][0] = c[0] + sp * ct * e1[0] + cp * dir[0] + sp * st * e2[0];
                g[j][k][1] = c[1] + sp * ct * e1[1] + cp * dir[1] + sp * st * e2[1];
                g[j][k][2] = c[2] + sp * ct * e1[2] + cp * dir[2] + sp * st * e2[2];
                g[j][k][3] = phi;
            }
        }
        return g;
    }

    private static int radialMax(int k, int sb) {
        if (hash(k * 71 + sb) < 0.4f) return 4 + (int) (hash(k * 13 + sb) * (J - 4));
        return J;
    }

    public static void web(VertexConsumer vc, Matrix4f m, float[][][] g, float phiReveal, float fade, long seed, float t) {
        int sb = (int) (seed & 255L);
        for (int j = 0; j < J; j++) {
            for (int k = 0; k < K; k++) {
                float[] a = g[j][k];
                float[] b = g[j + 1][k];
                float[] c = g[j + 1][(k + 1) % K];
                boolean radialOn = (attached(j, k - 1, t, sb) || attached(j, k, t, sb)) && j < radialMax(k, sb);
                boolean ringOn = attached(j, k, t, sb) || attached(j + 1, k, t, sb);
                if (a[3] < phiReveal && radialOn) {
                    float f = Mth.clamp((phiReveal - a[3]) / Math.max(1e-4f, b[3] - a[3]), 0f, 1f);
                    float[] e = lerp(a, b, f);
                    ribbon(vc, m, a, e, sphR * 0.008f, 0.12f * fade);
                    ribbon(vc, m, a, e, sphR * 0.002f, 0.95f * fade);
                }
                if (b[3] <= phiReveal && ringOn && hash(j * 977 + k * 131 + sb) > 0.15f) {
                    ribbon(vc, m, b, c, sphR * 0.008f, 0.12f * fade);
                    ribbon(vc, m, b, c, sphR * 0.002f, 0.95f * fade);
                }
                if (j >= 2 && c[3] <= phiReveal && attached(j, k, t, sb) && hash(j * 313 + k * 57 + sb) > 0.82f) {
                    ribbon(vc, m, a, c, sphR * 0.008f, 0.10f * fade);
                    ribbon(vc, m, a, c, sphR * 0.002f, 0.9f * fade);
                }
            }
        }
    }

    // ---- placas que se soltam e caem ----
    private static float detachTime(int j, int k, int sb) {
        if (j < 3 || j >= 12) return Float.MAX_VALUE;
        if (hash(j * 211 + k * 37 + sb) > 0.25f) return Float.MAX_VALUE;
        float x = (float) Math.pow(j / (float) J, 1.4);
        return SkyRiftEntity.CRACK_TICKS * (0.30f + 0.85f * x) + hash(j * 7 + k * 131 + sb) * 50f;
    }

    private static boolean attached(int j, int k, float t, int sb) {
        if (j < 0 || j >= J) return false;
        int kk = ((k % K) + K) % K;
        return t < detachTime(j, kk, sb);
    }

    /** Cantos (mundo) da placa caindo + alpha em [4][0]; null se já pousou. */
    private static float[][] fallingCorners(float[][][] g, int j, int k, float age, int sb, float groundRel) {
        float[][] cs = {g[j][k], g[j][(k + 1) % K], g[j + 1][(k + 1) % K], g[j + 1][k]};
        float cx = 0f, cy = 0f, cz = 0f;
        for (float[] v : cs) {
            cx += v[0] * 0.25f;
            cy += v[1] * 0.25f;
            cz += v[2] * 0.25f;
        }
        float h1 = hash(j * 17 + k * 91 + sb), h2 = hash(j * 53 + k * 7 + sb + 1000);
        float py = cy - 0.02f * age * age;
        float alpha = Mth.clamp((py - groundRel) / 25f, 0f, 1f);
        if (alpha <= 0f) return null;
        float hx = cx - ccx, hz = cz - ccz;
        float len = Mth.sqrt(hx * hx + hz * hz) + 1e-3f;
        float drift = 0.04f * age;
        float px = cx + hx / len * drift, pz = cz + hz / len * drift;
        float rx = age * (0.01f + 0.04f * h1), ry = age * (0.01f + 0.04f * h2);
        float[][] out = new float[5][3];
        for (int i = 0; i < 4; i++) {
            float lx = cs[i][0] - cx, ly = cs[i][1] - cy, lz = cs[i][2] - cz;
            float x1 = lx * Mth.cos(ry) + lz * Mth.sin(ry);
            float z1 = -lx * Mth.sin(ry) + lz * Mth.cos(ry);
            float y2 = ly * Mth.cos(rx) - z1 * Mth.sin(rx);
            float z2 = ly * Mth.sin(rx) + z1 * Mth.cos(rx);
            out[i][0] = px + x1;
            out[i][1] = py + y2;
            out[i][2] = pz + z2;
        }
        out[4][0] = alpha;
        return out;
    }

    public static void shatterFill(VertexConsumer vc, Matrix4f m, float[][][] g, float t, float groundRel,
                             long seed, float[] sky, float fade) {
        int sb = (int) (seed & 255L);
        for (int j = 3; j < 12; j++) {
            for (int k = 0; k < K; k++) {
                float td = detachTime(j, k, sb);
                if (t < td) continue;
                float[][] p = fallingCorners(g, j, k, t - td, sb, groundRel);
                if (p == null) continue;
                quad(vc, m, sky[0], sky[1], sky[2], 0.97f * fade * p[4][0],
                        p[0][0], p[0][1], p[0][2], p[1][0], p[1][1], p[1][2],
                        p[2][0], p[2][1], p[2][2], p[3][0], p[3][1], p[3][2]);
            }
        }
    }

    public static void shatterEdges(VertexConsumer vc, Matrix4f m, float[][][] g, float t, float groundRel,
                              long seed, float fade) {
        int sb = (int) (seed & 255L);
        for (int j = 3; j < 12; j++) {
            for (int k = 0; k < K; k++) {
                float td = detachTime(j, k, sb);
                if (t < td) continue;
                float[][] p = fallingCorners(g, j, k, t - td, sb, groundRel);
                if (p == null) continue;
                float al = fade * p[4][0];
                quad(vc, m, 1f, 1f, 1f, 0.10f * al,
                        p[0][0], p[0][1], p[0][2], p[1][0], p[1][1], p[1][2],
                        p[2][0], p[2][1], p[2][2], p[3][0], p[3][1], p[3][2]);
                float[] n = {
                        (p[1][1] - p[0][1]) * (p[3][2] - p[0][2]) - (p[1][2] - p[0][2]) * (p[3][1] - p[0][1]),
                        (p[1][2] - p[0][2]) * (p[3][0] - p[0][0]) - (p[1][0] - p[0][0]) * (p[3][2] - p[0][2]),
                        (p[1][0] - p[0][0]) * (p[3][1] - p[0][1]) - (p[1][1] - p[0][1]) * (p[3][0] - p[0][0])};
                for (int i = 0; i < 4; i++) {
                    edge3(vc, m, p[i], p[(i + 1) % 4], n, sphR * 0.0026f, 0.9f * al);
                }
            }
        }
    }

    private static void edge3(VertexConsumer vc, Matrix4f m, float[] p, float[] q, float[] n, float w, float a) {
        float dx = q[0] - p[0], dy = q[1] - p[1], dz = q[2] - p[2];
        float px = n[1] * dz - n[2] * dy, py = n[2] * dx - n[0] * dz, pz = n[0] * dy - n[1] * dx;
        float len = Mth.sqrt(px * px + py * py + pz * pz);
        if (len < 1e-4f) return;
        float s = w * 0.5f / len;
        px *= s;
        py *= s;
        pz *= s;
        quad(vc, m, 1f, 1f, 1f, a,
                p[0] + px, p[1] + py, p[2] + pz,
                p[0] - px, p[1] - py, p[2] - pz,
                q[0] - px, q[1] - py, q[2] - pz,
                q[0] + px, q[1] + py, q[2] + pz);
    }

    public static void panes(VertexConsumer vc, Matrix4f m, float[][][] g, float phiReveal, float fade, long seed, float t) {
        int sb = (int) (seed & 255L);
        for (int j = 0; j < J; j++) {
            for (int k = 0; k < K; k++) {
                if (!attached(j, k, t, sb)) continue;
                float[] a = g[j][k], b = g[j][(k + 1) % K], c = g[j + 1][(k + 1) % K], d = g[j + 1][k];
                if (c[3] > phiReveal || d[3] > phiReveal) continue;
                float al = (0.03f + 0.07f * hash(j * 131 + k)) * fade;
                quad(vc, m, 1f, 1f, 1f, al,
                        a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]);
            }
        }
    }

    /** Painéis que já caíram: buracos escuros em volta do centro. */
    public static void brokenPanes(VertexConsumer vc, Matrix4f m, float[][][] g, float phiReveal, float fade, long seed, float[] sky, float t) {
        int sb = (int) (seed & 255L);
        for (int j = 2; j < 7; j++) {
            for (int k = 0; k < K; k++) {
                if (!attached(j, k, t, sb)) continue;
                if (hash(j * 53 + k * 29 + sb) > 0.4f) continue;
                float[] a = g[j][k], b = g[j][(k + 1) % K], c = g[j + 1][(k + 1) % K], d = g[j + 1][k];
                if (c[3] > phiReveal || d[3] > phiReveal) continue;
                quad(vc, m, 0.01f, 0.01f, 0.04f, 0.96f * fade,
                        a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]);
            }
        }
    }

    private static void ribbon(VertexConsumer vc, Matrix4f m, float[] p, float[] q, float w, float a) {
        float mx = (p[0] + q[0]) * 0.5f - ccx, my = (p[1] + q[1]) * 0.5f - ccy, mz = (p[2] + q[2]) * 0.5f - ccz;
        float dx = q[0] - p[0], dy = q[1] - p[1], dz = q[2] - p[2];
        float px = my * dz - mz * dy, py = mz * dx - mx * dz, pz = mx * dy - my * dx;
        float len = Mth.sqrt(px * px + py * py + pz * pz);
        if (len < 1e-4f) return;
        float s = w * 0.5f / len;
        px *= s;
        py *= s;
        pz *= s;
        quad(vc, m, 1f, 1f, 1f, a,
                p[0] + px, p[1] + py, p[2] + pz,
                p[0] - px, p[1] - py, p[2] - pz,
                q[0] - px, q[1] - py, q[2] - pz,
                q[0] + px, q[1] + py, q[2] + pz);
    }

    private static float[] lerp(float[] a, float[] b, float f) {
        return new float[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f,
                a[2] + (b[2] - a[2]) * f, a[3] + (b[3] - a[3]) * f};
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
