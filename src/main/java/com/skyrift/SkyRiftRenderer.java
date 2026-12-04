package com.skyrift;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Random;

public class SkyRiftRenderer extends EntityRenderer<SkyRiftEntity> {
    // true = raio branco (versão antiga); false = tentáculo escuro como no vídeo
    private static final boolean WHITE_BEAM = false;

    private static final float DOME_R = 400f;
    private static final int J = 16;
    private static final int K = 40;
    private static final float PHI_MAX = 1.2f;

    public SkyRiftRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public boolean shouldRender(SkyRiftEntity e, Frustum f, double x, double y, double z) {
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(SkyRiftEntity e) {
        return new ResourceLocation("minecraft", "textures/misc/white.png");
    }

    @Override
    public void render(SkyRiftEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float t = e.tickCount + pt;
        float crack = Mth.clamp(t / SkyRiftEntity.CRACK_TICKS, 0f, 1f);
        crack = crack * crack * (3f - 2f * crack);
        float fade = 1f - Mth.clamp((t - SkyRiftEntity.CRACK_TICKS - SkyRiftEntity.BEAM_TICKS)
                / SkyRiftEntity.FADE_TICKS, 0f, 1f);
        boolean beamOn = t >= SkyRiftEntity.CRACK_TICKS;
        float R = SkyRiftEntity.beamRadius(t) * (1f + 0.04f * Mth.sin(t * 0.9f));
        float voidR = beamOn ? R * 1.6f : 14f * crack;
        float groundRel = e.groundRel();
        long seed = e.getId() * 7919L + 13L;
        Matrix4f m = ps.last().pose();

        float[] sky = {0.47f, 0.65f, 1.0f};
        if (e.level() instanceof ClientLevel cl) {
            Vec3 c = cl.getSkyColor(e.position(), pt);
            sky = new float[]{(float) c.x, (float) c.y, (float) c.z};
        }

        float[][][] g = grid(seed);
        float phiReveal = PHI_MAX * crack;
        float[] rr = raggedRadii(seed, voidR, 22);

        float eyeAppear = Mth.clamp((crack - 0.25f) / 0.15f, 0f, 1f);
        float eyeOut = beamOn ? 1f - Mth.clamp((t - SkyRiftEntity.CRACK_TICKS) / 12f, 0f, 1f) : 1f;
        float open = Mth.clamp((crack - 0.4f) / 0.25f, 0f, 1f);
        float eyeA = fade * eyeAppear * eyeOut;

        VertexConsumer dark = buf.getBuffer(RenderType.debugQuads());
        brokenPanes(dark, m, g, phiReveal, fade, seed, sky);
        voidDisc(dark, m, -0.03f, rr, 0.01f, 0.01f, 0.03f, 0.97f * fade);
        if (eyeA > 0.01f) eye(dark, m, voidR * 0.5f, open, eyeA);
        if (beamOn && !WHITE_BEAM) {
            float botY = (float) (e.frontY(t) - e.getY());
            float tFade = 1f - Mth.clamp((t - SkyRiftEntity.CRACK_TICKS - SkyRiftEntity.BEAM_TICKS) / 25f, 0f, 1f);
            tentacle(dark, m, t, botY, R * 0.6f, tFade, seed);
        }
        pieces(dark, m, e.getId(), t, crack, fade, groundRel, voidR, true, sky);

        VertexConsumer glow = buf.getBuffer(RenderType.lightning());
        panes(glow, m, g, phiReveal, fade);
        web(glow, m, g, phiReveal, fade, seed);
        raggedRing(glow, m, rr, fade);
        pieces(glow, m, e.getId(), t, crack, fade, groundRel, voidR, false, sky);

        if (beamOn && WHITE_BEAM) {
            float botY = (float) (e.frontY(t) - e.getY());
            float[] radii = {0.45f, 0.7f, 1.0f, 1.45f, 2.1f};
            float[] alphas = {1f, 0.55f, 0.3f, 0.15f, 0.07f};
            for (int k = 0; k < radii.length; k++) {
                cone(glow, m, R * radii[k] * 0.55f, R * radii[k], -0.05f, botY, 28, 1f, 1f, 1f, alphas[k] * fade);
            }
            disc(glow, m, botY + 0.05f, R * 2.6f, 28, 1f, 1f, 1f, 0.45f * fade);
            disc(glow, m, botY + 0.06f, R * 1.5f, 28, 1f, 1f, 1f, 0.9f * fade);
        }
    }

    private void eye(VertexConsumer vc, Matrix4f m, float ir, float open, float a) {
        if (open < 0.2f) {
            ellipse(vc, m, -0.08f, 0f, 0f, ir * 1.1f, ir * 0.06f, 20, 0.25f, 0.27f, 0.33f, a);
            return;
        }
        float rz = ir * open;
        ellipse(vc, m, -0.10f, 0f, 0f, ir, rz, 28, 0.10f, 0.22f, 0.45f, a);
        ellipse(vc, m, -0.12f, 0f, 0f, ir * 0.78f, rz * 0.78f, 28, 0.30f, 0.55f, 0.85f, a);
        ellipse(vc, m, -0.14f, 0f, 0f, ir * 0.60f, rz * 0.60f, 28, 0.10f, 0.24f, 0.50f, a);
        ellipse(vc, m, -0.16f, 0f, 0f, ir * 0.38f, rz * 0.38f, 20, 0.01f, 0.01f, 0.03f, a);
        ellipse(vc, m, -0.18f, -ir * 0.2f, -rz * 0.2f, ir * 0.09f, rz * 0.09f, 12, 0.9f, 0.95f, 1f, a);
    }

    private void ellipse(VertexConsumer vc, Matrix4f m, float y, float cx, float cz, float rx, float rz,
                         int n, float r, float g, float b, float a) {
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            quad(vc, m, r, g, b, a, cx, y, cz,
                    cx + Mth.cos(a0) * rx, y, cz + Mth.sin(a0) * rz,
                    cx + Mth.cos(a1) * rx, y, cz + Mth.sin(a1) * rz,
                    cx + Mth.cos(a1) * rx, y, cz + Mth.sin(a1) * rz);
        }
    }

    private void tentacle(VertexConsumer vc, Matrix4f m, float t, float botY, float rad, float alpha, long seed) {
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

    private float[][][] grid(long seed) {
        Random rnd = new Random(seed);
        float[][][] g = new float[J + 1][K][4];
        for (int j = 0; j <= J; j++) {
            float p0 = PHI_MAX * (float) Math.pow(j / (float) J, 1.5);
            float p1 = PHI_MAX * (float) Math.pow(Math.min(j + 1, J) / (float) J, 1.5);
            float step = Math.max(p1 - p0, PHI_MAX * 0.04f);
            for (int k = 0; k < K; k++) {
                float jp = (rnd.nextFloat() - 0.5f) * 0.6f * step;
                float jt = (rnd.nextFloat() - 0.5f) * 0.8f;
                float phi = j == 0 ? 0f : p0 + jp;
                float th = (k + (j == 0 ? 0f : jt)) * Mth.TWO_PI / K;
                float sp = Mth.sin(phi);
                g[j][k][0] = DOME_R * sp * Mth.cos(th);
                g[j][k][1] = -DOME_R + DOME_R * Mth.cos(phi);
                g[j][k][2] = DOME_R * sp * Mth.sin(th);
                g[j][k][3] = phi;
            }
        }
        return g;
    }

    private void web(VertexConsumer vc, Matrix4f m, float[][][] g, float phiReveal, float fade, long seed) {
        int sb = (int) (seed & 255L);
        for (int j = 0; j < J; j++) {
            for (int k = 0; k < K; k++) {
                float[] a = g[j][k];
                float[] b = g[j + 1][k];
                float[] c = g[j + 1][(k + 1) % K];
                if (a[3] < phiReveal) {
                    float f = Mth.clamp((phiReveal - a[3]) / Math.max(1e-4f, b[3] - a[3]), 0f, 1f);
                    float[] e = lerp(a, b, f);
                    ribbon(vc, m, a, e, 2.8f, 0.12f * fade);
                    ribbon(vc, m, a, e, 0.7f, 0.95f * fade);
                }
                if (b[3] <= phiReveal && hash(j * 977 + k * 131 + sb) > 0.15f) {
                    ribbon(vc, m, b, c, 2.8f, 0.12f * fade);
                    ribbon(vc, m, b, c, 0.7f, 0.95f * fade);
                }
            }
        }
    }

    private void panes(VertexConsumer vc, Matrix4f m, float[][][] g, float phiReveal, float fade) {
        for (int j = 0; j < J; j++) {
            for (int k = 0; k < K; k++) {
                float[] a = g[j][k], b = g[j][(k + 1) % K], c = g[j + 1][(k + 1) % K], d = g[j + 1][k];
                if (c[3] > phiReveal || d[3] > phiReveal) continue;
                float al = (0.03f + 0.07f * hash(j * 131 + k)) * fade;
                quad(vc, m, 1f, 1f, 1f, al,
                        a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]);
            }
        }
    }

    private void brokenPanes(VertexConsumer vc, Matrix4f m, float[][][] g, float phiReveal, float fade, long seed, float[] sky) {
        int sb = (int) (seed & 255L);
        for (int j = 2; j < 7; j++) {
            for (int k = 0; k < K; k++) {
                if (hash(j * 53 + k * 29 + sb) > 0.4f) continue;
                float[] a = g[j][k], b = g[j][(k + 1) % K], c = g[j + 1][(k + 1) % K], d = g[j + 1][k];
                if (c[3] > phiReveal || d[3] > phiReveal) continue;
                quad(vc, m, sky[0] * 0.55f, sky[1] * 0.55f, sky[2] * 0.6f, 0.93f * fade,
                        a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]);
            }
        }
    }

    private void ribbon(VertexConsumer vc, Matrix4f m, float[] p, float[] q, float w, float a) {
        float mx = (p[0] + q[0]) * 0.5f, my = (p[1] + q[1]) * 0.5f + DOME_R, mz = (p[2] + q[2]) * 0.5f;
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

    private float[] raggedRadii(long seed, float rad, int n) {
        Random rnd = new Random(seed ^ 0x5DEECE66DL);
        float[] rr = new float[n];
        for (int i = 0; i < n; i++) rr[i] = rad * (0.72f + rnd.nextFloat() * 0.55f);
        return rr;
    }

    private void voidDisc(VertexConsumer vc, Matrix4f m, float y, float[] rr,
                          float r, float g, float b, float a) {
        int n = rr.length;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float a0 = i * Mth.TWO_PI / n, a1 = j * Mth.TWO_PI / n;
            quad(vc, m, r, g, b, a, 0f, y, 0f,
                    Mth.cos(a0) * rr[i], y, Mth.sin(a0) * rr[i],
                    Mth.cos(a1) * rr[j], y, Mth.sin(a1) * rr[j],
                    Mth.cos(a1) * rr[j], y, Mth.sin(a1) * rr[j]);
        }
    }

    private void raggedRing(VertexConsumer vc, Matrix4f m, float[] rr, float fade) {
        int n = rr.length;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float a0 = i * Mth.TWO_PI / n, a1 = j * Mth.TWO_PI / n;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            quad(vc, m, 1f, 1f, 1f, 0.8f * fade,
                    c0 * rr[i], 0f, s0 * rr[i], c0 * (rr[i] + 0.6f), 0f, s0 * (rr[i] + 0.6f),
                    c1 * (rr[j] + 0.6f), 0f, s1 * (rr[j] + 0.6f), c1 * rr[j], 0f, s1 * rr[j]);
        }
    }

    private void pieces(VertexConsumer vc, Matrix4f m, int id, float t, float crack, float fade,
                        float groundRel, float voidR, boolean opaque, float[] sky) {
        if (crack < 0.25f) return;
        int n = opaque ? 18 : 16;
        for (int i = 0; i < n; i++) {
            Random sr = new Random(id * 131L + i * 977L + (opaque ? 7L : 0L));
            float speed = 0.6f + sr.nextFloat() * 0.8f;
            float period = 260f;
            float phase = sr.nextFloat() * period;
            float life = ((t * speed + phase) % period) / period;
            float size = opaque ? 5f + sr.nextFloat() * 9f : 6f + sr.nextFloat() * 12f;
            float j1 = 0.6f + sr.nextFloat() * 0.6f, j2 = 0.6f + sr.nextFloat() * 0.6f;
            float rx0 = sr.nextFloat() * Mth.TWO_PI, ry0 = sr.nextFloat() * Mth.TWO_PI;
            float rate = 0.015f + sr.nextFloat() * 0.04f;
            float th = sr.nextFloat() * Mth.TWO_PI;
            float rho = sr.nextFloat() * Math.max(2f, voidR);
            float phi = 0.2f + sr.nextFloat() * 0.8f;
            float sx, sy, sz;
            if (opaque && i % 3 == 0) {
                sx = Mth.cos(th) * rho;
                sz = Mth.sin(th) * rho;
                sy = 0f;
            } else {
                sx = DOME_R * Mth.sin(phi) * Mth.cos(th);
                sz = DOME_R * Mth.sin(phi) * Mth.sin(th);
                sy = -DOME_R + DOME_R * Mth.cos(phi);
            }
            float cy = sy + life * (groundRel - sy);
            float vis = Mth.clamp(life * 10f, 0f, 1f) * (1f - Mth.clamp((life - 0.92f) * 12f, 0f, 1f)) * crack;
            float s = size * vis;
            if (s < 0.05f) continue;
            float rx = rx0 + t * rate, ry = ry0 + t * rate * 0.7f;
            if (opaque) {
                piece(vc, m, sx, cy, sz, s, j1, j2, rx, ry, sky[0], sky[1], sky[2], 0.97f * fade);
            } else {
                piece(vc, m, sx, cy, sz, s, j1, j2, rx, ry, 0.65f, 0.85f, 1f, 0.30f * fade);
                piece(vc, m, sx, cy, sz, s * 1.12f, j1, j2, rx, ry, 1f, 1f, 1f, 0.10f * fade);
            }
        }
    }

    private void piece(VertexConsumer vc, Matrix4f m, float cx, float cy, float cz, float s,
                       float j1, float j2, float rx, float ry,
                       float r, float g, float b, float a) {
        float[] v0 = rot(s * j1, 0f, rx, ry);
        float[] v1 = rot(-0.6f * s, 0.9f * s * j2, rx, ry);
        float[] v2 = rot(-0.4f * s * j2, -0.8f * s, rx, ry);
        quad(vc, m, r, g, b, a,
                cx + v0[0], cy + v0[1], cz + v0[2],
                cx + v1[0], cy + v1[1], cz + v1[2],
                cx + v2[0], cy + v2[1], cz + v2[2],
                cx + v2[0], cy + v2[1], cz + v2[2]);
    }

    private static float[] rot(float x, float y, float rx, float ry) {
        float y1 = y * Mth.cos(rx), z1 = y * Mth.sin(rx);
        return new float[]{x * Mth.cos(ry) + z1 * Mth.sin(ry), y1, -x * Mth.sin(ry) + z1 * Mth.cos(ry)};
    }

    private void cone(VertexConsumer vc, Matrix4f m, float rTop, float rBot, float y0, float y1, int n,
                      float r, float g, float b, float a) {
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            quad(vc, m, r, g, b, a,
                    Mth.cos(a0) * rTop, y0, Mth.sin(a0) * rTop,
                    Mth.cos(a1) * rTop, y0, Mth.sin(a1) * rTop,
                    Mth.cos(a1) * rBot, y1, Mth.sin(a1) * rBot,
                    Mth.cos(a0) * rBot, y1, Mth.sin(a0) * rBot);
        }
    }

    private void disc(VertexConsumer vc, Matrix4f m, float y, float rad, int n,
                      float r, float g, float b, float a) {
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            quad(vc, m, r, g, b, a, 0f, y, 0f,
                    Mth.cos(a0) * rad, y, Mth.sin(a0) * rad,
                    Mth.cos(a1) * rad, y, Mth.sin(a1) * rad,
                    Mth.cos(a1) * rad, y, Mth.sin(a1) * rad);
        }
    }

    private void quad(VertexConsumer vc, Matrix4f m, float r, float g, float b, float a, float... p) {
        for (int i = 0; i < 4; i++) vert(vc, m, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], r, g, b, a);
        for (int i = 3; i >= 0; i--) vert(vc, m, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], r, g, b, a);
    }

    private void vert(VertexConsumer vc, Matrix4f m, float x, float y, float z,
                      float r, float g, float b, float a) {
        vc.vertex(m, x, y, z).color(r, g, b, a).endVertex();
    }
                    }
