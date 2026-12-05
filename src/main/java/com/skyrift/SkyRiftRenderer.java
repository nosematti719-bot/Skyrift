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
    // true = raio branco (versão antiga)
    private static final boolean WHITE_BEAM = false;
    // true = braços mecânicos com luzes vermelhas; false = tentáculo
    private static final boolean MECH = true;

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

        // ---------- passada escura ----------
        VertexConsumer dark = buf.getBuffer(RenderType.debugQuads());
        brokenPanes(dark, m, g, phiReveal, fade, seed, sky, t);
        voidDisc(dark, m, -0.03f, rr, 0.01f, 0.01f, 0.03f, 0.97f * fade);
        if (eyeA > 0.01f) eye(dark, m, voidR * 0.5f, open, eyeA);
        if (beamOn && !WHITE_BEAM) {
            float botY = (float) (e.frontY(t) - e.getY());
            float tFade = 1f - Mth.clamp((t - SkyRiftEntity.CRACK_TICKS - SkyRiftEntity.BEAM_TICKS) / 25f, 0f, 1f);
            if (MECH) mechArms(dark, m, t, botY, voidR, tFade * fade, seed, false);
            else tentacle(dark, m, t, botY, R * 0.6f, tFade, seed);
        }
        shatterFill(dark, m, g, t, groundRel, seed, sky, fade);

        // ---------- passada brilhante ----------
        VertexConsumer glow = buf.getBuffer(RenderType.lightning());
        panes(glow, m, g, phiReveal, fade, seed, t);
        web(glow, m, g, phiReveal, fade, seed, t);
        float redMix = (MECH && beamOn) ? Mth.clamp((t - SkyRiftEntity.CRACK_TICKS) / 20f, 0f, 1f) : 0f;
        raggedRing(glow, m, rr, fade, redMix);
        if (beamOn && !WHITE_BEAM && MECH) {
            float botY2 = (float) (e.frontY(t) - e.getY());
            float tFade2 = 1f - Mth.clamp((t - SkyRiftEntity.CRACK_TICKS - SkyRiftEntity.BEAM_TICKS) / 25f, 0f, 1f);
            mechArms(glow, m, t, botY2, voidR, tFade2 * fade, seed, true);
        }
        shatterEdges(glow, m, g, t, groundRel, seed, fade);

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

    // ================= olho =================
    private void eye(VertexConsumer vc, Matrix4f m, float ir, float open, float a) {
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

    // ================= braços mecânicos =================
    private void mechArms(VertexConsumer vc, Matrix4f m, float t, float botY, float voidR,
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

    private void link(VertexConsumer vc, Matrix4f m, float[] p, float[] q, float w, int id,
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

    private void box(VertexConsumer vc, Matrix4f m, float[] p, float[] q, float[] u, float[] v,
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

    private void cube(VertexConsumer vc, Matrix4f m, float cx, float cy, float cz, float h,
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

    // ================= cúpula de vidro rachada =================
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

    private void web(VertexConsumer vc, Matrix4f m, float[][][] g, float phiReveal, float fade, long seed, float t) {
        int sb = (int) (seed & 255L);
        for (int j = 0; j < J; j++) {
            for (int k = 0; k < K; k++) {
                float[] a = g[j][k];
                float[] b = g[j + 1][k];
                float[] c = g[j + 1][(k + 1) % K];
                boolean radialOn = attached(j, k - 1, t, sb) || attached(j, k, t, sb);
                boolean ringOn = attached(j, k, t, sb) || attached(j + 1, k, t, sb);
                if (a[3] < phiReveal && radialOn) {
                    float f = Mth.clamp((phiReveal - a[3]) / Math.max(1e-4f, b[3] - a[3]), 0f, 1f);
                    float[] e = lerp(a, b, f);
                    ribbon(vc, m, a, e, 2.8f, 0.12f * fade);
                    ribbon(vc, m, a, e, 0.7f, 0.95f * fade);
                }
                if (b[3] <= phiReveal && ringOn && hash(j * 977 + k * 131 + sb) > 0.15f) {
                    ribbon(vc, m, b, c, 2.8f, 0.12f * fade);
                    ribbon(vc, m, b, c, 0.7f, 0.95f * fade);
                }
            }
        }
    }

    // ---- placas que se soltam e caem ----
    private float detachTime(int j, int k, int sb) {
        if (j < 2 || j >= J) return Float.MAX_VALUE;
        if (hash(j * 211 + k * 37 + sb) > 0.55f) return Float.MAX_VALUE;
        float x = (float) Math.pow(j / (float) J, 1.5);
        return SkyRiftEntity.CRACK_TICKS * (0.30f + 0.85f * x) + hash(j * 7 + k * 131 + sb) * 50f;
    }

    private boolean attached(int j, int k, float t, int sb) {
        if (j < 0 || j >= J) return false;
        int kk = ((k % K) + K) % K;
        return t < detachTime(j, kk, sb);
    }

    /** Cantos (mundo) da placa caindo + alpha em [4][0]; null se já pousou. */
    private float[][] fallingCorners(float[][][] g, int j, int k, float age, int sb, float groundRel) {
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
        float len = Mth.sqrt(cx * cx + cz * cz) + 1e-3f;
        float drift = 0.04f * age;
        float px = cx + cx / len * drift, pz = cz + cz / len * drift;
        float rx = age * (0.01f + 0.04f * h1), ry = age * (0.01f + 0.04f * h2);
        float[][] out = new float[5][3];
        for (int i = 0; i < 4; i++) {
            float lx = cs[i][0] - cx, ly = cs[i][1] - cy, lz = cs[i][2] - cz;
            float x1 = lx * Mth.cos(ry) + lz * Mth
