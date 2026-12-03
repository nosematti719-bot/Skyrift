package com.skyrift;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.Random;

public class SkyRiftRenderer extends EntityRenderer<SkyRiftEntity> {
    private static final int ARMS = 14;
    private static final float REACH = 45f;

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
        float voidR = beamOn ? R * 1.5f : 10f * crack;
        float reveal = REACH * crack;
        long seed = e.getId() * 7919L + 13L;
        Matrix4f m = ps.last().pose();

        VertexConsumer dark = buf.getBuffer(RenderType.debugQuads());
        arms(dark, m, new Random(seed), reveal, fade, false);
        disc(dark, m, -0.03f, voidR, 32, 0f, 0f, 0f, 0.97f * fade);

        VertexConsumer glow = buf.getBuffer(RenderType.lightning());
        arms(glow, m, new Random(seed), reveal, fade, true);
        ring(glow, m, 0f, voidR, voidR + 0.8f, 32, 1f, 1f, 1f, fade);
        ring(glow, m, 0f, voidR + 0.8f, voidR + 3.5f, 32, 1f, 1f, 1f, 0.2f * fade);
        shards(glow, m, e.getId(), t, crack, fade);

        if (beamOn) {
            float botY = (float) (e.frontY(t) - e.getY());
            float[] radii = {0.45f, 0.7f, 1.0f, 1.45f, 2.1f};
            float[] alphas = {1f, 0.55f, 0.3f, 0.15f, 0.07f};
            for (int k = 0; k < radii.length; k++) {
                cylinder(glow, m, R * radii[k], -0.05f, botY, 28, 1f, 1f, 1f, alphas[k] * fade);
            }
            disc(glow, m, botY + 0.05f, R * 2.6f, 28, 1f, 1f, 1f, 0.45f * fade);
            disc(glow, m, botY + 0.06f, R * 1.5f, 28, 1f, 1f, 1f, 0.9f * fade);
        }
    }

    private void arms(VertexConsumer vc, Matrix4f m, Random rnd, float reveal, float fade, boolean glow) {
        for (int i = 0; i < ARMS; i++) {
            float ang = i * Mth.TWO_PI / ARMS + (rnd.nextFloat() - 0.5f) * 0.4f;
            arm(vc, m, rnd, 0f, 0f, ang, 8, reveal, 2.4f, 0, fade, glow);
        }
    }

    private void arm(VertexConsumer vc, Matrix4f m, Random rnd, float x, float z, float ang,
                     int segs, float reveal, float width, int depth, float fade, boolean glow) {
        float dist = 0f;
        for (int i = 0; i < segs; i++) {
            float len = 3f + rnd.nextFloat() * 3f;
            float na = ang + (rnd.nextFloat() - 0.5f) * 1.1f;
            float dx = Mth.cos(na), dz = Mth.sin(na);
            float w = width * (1f - 0.65f * i / segs);
            float frac = Mth.clamp((reveal - dist) / len, 0f, 1f);
            if (frac > 0f) {
                float ex = x + dx * len * frac, ez = z + dz * len * frac;
                float px = -dz, pz = dx;
                if (!glow) {
                    strip(vc, m, x, z, ex, ez, px, pz, -w * 0.5f, w * 0.5f, -0.02f, 0f, 0f, 0f, 0.95f * fade);
                } else {
                    float g = 0.35f;
                    strip(vc, m, x, z, ex, ez, px, pz, w * 0.5f, w * 0.5f + g, 0f, 1f, 1f, 1f, fade);
                    strip(vc, m, x, z, ex, ez, px, pz, -w * 0.5f - g, -w * 0.5f, 0f, 1f, 1f, 1f, fade);
                    strip(vc, m, x, z, ex, ez, px, pz, w * 0.5f + g, w * 0.5f + g + 1.6f, 0f, 1f, 1f, 1f, 0.16f * fade);
                    strip(vc, m, x, z, ex, ez, px, pz, -w * 0.5f - g - 1.6f, -w * 0.5f - g, 0f, 1f, 1f, 1f, 0.16f * fade);
                }
            }
            if (depth == 0 && i > 0 && rnd.nextFloat() < 0.45f) {
                float ca = na + (rnd.nextBoolean() ? 1 : -1) * (0.5f + rnd.nextFloat() * 0.7f);
                arm(vc, m, rnd, x, z, ca, 4, reveal - dist, width * 0.6f, 1, fade, glow);
            }
            x += dx * len;
            z += dz * len;
            dist += len;
            ang = na;
        }
    }

    private void shards(VertexConsumer vc, Matrix4f m, int id, float t, float crack, float fade) {
        if (crack < 0.2f) return;
        for (int i = 0; i < 50; i++) {
            Random sr = new Random(id * 31L + i * 101L);
            float a = sr.nextFloat() * Mth.TWO_PI;
            float rho = 2f + sr.nextFloat() * 28f;
            float speed = 0.25f + sr.nextFloat() * 0.5f;
            float phase = sr.nextFloat() * 80f;
            float size = 0.5f + sr.nextFloat() * 1.4f;
            float spin = sr.nextFloat() * Mth.TWO_PI;
            float life = ((t * speed + phase) % 80f) / 80f;
            float s = size * Mth.sin(life * Mth.PI) * crack;
            if (s <= 0.01f) continue;
            float ang = a + t * 0.01f;
            float cx = Mth.cos(ang) * rho, cz = Mth.sin(ang) * rho, cy = -life * 70f;
            octa(vc, m, cx, cy, cz, s, spin + t * 0.1f, 1f, 1f, 1f, 0.9f * fade);
            octa(vc, m, cx, cy, cz, s * 1.7f, spin + t * 0.1f, 1f, 1f, 1f, 0.15f * fade);
        }
    }

    private void octa(VertexConsumer vc, Matrix4f m, float cx, float cy, float cz, float s, float rot,
                      float r, float g, float b, float a) {
        float c = Mth.cos(rot) * s, sn = Mth.sin(rot) * s;
        float[][] eq = {{c, -sn}, {sn, c}, {-c, sn}, {-sn, -c}};
        float top = s * 1.2f, bot = -s * 1.8f;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            quad(vc, m, r, g, b, a, cx, cy + top, cz, cx + eq[i][0], cy, cz + eq[i][1],
                    cx + eq[j][0], cy, cz + eq[j][1], cx + eq[j][0], cy, cz + eq[j][1]);
            quad(vc, m, r, g, b, a, cx, cy + bot, cz, cx + eq[i][0], cy, cz + eq[i][1],
                    cx + eq[j][0], cy, cz + eq[j][1], cx + eq[j][0], cy, cz + eq[j][1]);
        }
    }

    private void strip(VertexConsumer vc, Matrix4f m, float x0, float z0, float x1, float z1,
                       float px, float pz, float s0, float s1, float y,
                       float r, float g, float b, float a) {
        quad(vc, m, r, g, b, a,
                x0 + px * s0, y, z0 + pz * s0,
                x0 + px * s1, y, z0 + pz * s1,
                x1 + px * s1, y, z1 + pz * s1,
                x1 + px * s0, y, z1 + pz * s0);
    }

    private void cylinder(VertexConsumer vc, Matrix4f m, float rad, float y0, float y1, int n,
                          float r, float g, float b, float a) {
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            float x0 = Mth.cos(a0) * rad, z0 = Mth.sin(a0) * rad;
            float x1 = Mth.cos(a1) * rad, z1 = Mth.sin(a1) * rad;
            quad(vc, m, r, g, b, a, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0);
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

    private void ring(VertexConsumer vc, Matrix4f m, float y, float r0, float r1, int n,
                      float r, float g, float b, float a) {
        if (r1 <= 0.01f) return;
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            quad(vc, m, r, g, b, a,
                    Mth.cos(a0) * r0, y, Mth.sin(a0) * r0,
                    Mth.cos(a0) * r1, y, Mth.sin(a0) * r1,
                    Mth.cos(a1) * r1, y, Mth.sin(a1) * r1,
                    Mth.cos(a1) * r0, y, Mth.sin(a1) * r0);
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
