package com.skyrift;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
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
    // true = braço mecânico gigante com luzes; false = tentáculo
    private static final boolean MECH = true;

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

        // esfera de vidro centrada na câmera: cobre o céu todo, com o buraco na direção da fenda
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 ep = e.position();
        float cxl = (float) (cam.x - ep.x), cyl = (float) (cam.y - ep.y), czl = (float) (cam.z - ep.z);
        float dr = Mth.sqrt(cxl * cxl + cyl * cyl + czl * czl);
        float dxn = 0f, dyn = 1f, dzn = 0f;
        if (dr > 1e-3f) {
            dxn = -cxl / dr;
            dyn = -cyl / dr;
            dzn = -czl / dr;
        }
        float e1x = -dzn, e1y = 0f, e1z = dxn;
        float l1 = Mth.sqrt(e1x * e1x + e1z * e1z);
        if (l1 < 1e-3f) {
            e1x = 1f;
            e1z = 0f;
        } else {
            e1x /= l1;
            e1z /= l1;
        }
        float e2x = dyn * e1z - dzn * e1y, e2y = dzn * e1x - dxn * e1z, e2z = dxn * e1y - dyn * e1x;
        float rs = 350f;
        float sc = rs / Math.max(80f, dr);
        Matrix4f mh = new Matrix4f(m).mul(new Matrix4f(
                e1x * sc, e1y * sc, e1z * sc, 0f,
                dxn * sc, dyn * sc, dzn * sc, 0f,
                e2x * sc, e2y * sc, e2z * sc, 0f,
                cxl + dxn * rs, cyl + dyn * rs, czl + dzn * rs, 1f));
        float[][][] g = GlassDome.grid(seed, new float[]{cxl, cyl, czl}, new float[]{dxn, dyn, dzn},
                new float[]{e1x, e1y, e1z}, new float[]{e2x, e2y, e2z}, rs);
        float phiReveal = GlassDome.PHI_MAX * crack;
        float[] rr = raggedRadii(seed, voidR, 22);

        // olho: aparece fechado, abre, e some quando o braço sai
        float eyeAppear = Mth.clamp((crack - 0.25f) / 0.15f, 0f, 1f);
        float eyeOut = beamOn ? 1f - Mth.clamp((t - SkyRiftEntity.CRACK_TICKS) / 12f, 0f, 1f) : 1f;
        float open = Mth.clamp((crack - 0.4f) / 0.25f, 0f, 1f);
        float eyeA = fade * eyeAppear * eyeOut;

        // ---------- passada escura ----------
        VertexConsumer dark = buf.getBuffer(RenderType.debugQuads());
        GlassDome.brokenPanes(dark, m, g, phiReveal, fade, seed, sky, t);
        voidDisc(dark, mh, -0.03f, rr, 0.01f, 0.01f, 0.03f, 0.97f * fade);
        if (eyeA > 0.01f) RiftParts.eye(dark, mh, voidR * 0.5f, open, eyeA, MECH);
        if (beamOn && !WHITE_BEAM) {
            float botY = (float) (e.frontY(t) - e.getY());
            float tFade = 1f - Mth.clamp((t - SkyRiftEntity.CRACK_TICKS - SkyRiftEntity.BEAM_TICKS) / 25f, 0f, 1f);
            if (MECH) MechArm.draw(dark, m, t, botY, voidR, tFade * fade, false, cxl, cyl, czl);
            else RiftParts.tentacle(dark, m, t, botY, R * 0.6f, tFade, seed);
        }
        GlassDome.shatterFill(dark, m, g, t, groundRel, seed, sky, fade);

        // ---------- passada brilhante ----------
        VertexConsumer glow = buf.getBuffer(RenderType.lightning());
        GlassDome.panes(glow, m, g, phiReveal, fade, seed, t);
        GlassDome.web(glow, m, g, phiReveal, fade, seed, t);
        float redMix = (MECH && beamOn) ? Mth.clamp((t - SkyRiftEntity.CRACK_TICKS) / 20f, 0f, 1f) : 0f;
        raggedRing(glow, mh, rr, fade, redMix);
        if (beamOn && !WHITE_BEAM && MECH) {
            float botY2 = (float) (e.frontY(t) - e.getY());
            float tFade2 = 1f - Mth.clamp((t - SkyRiftEntity.CRACK_TICKS - SkyRiftEntity.BEAM_TICKS) / 25f, 0f, 1f);
            MechArm.draw(glow, m, t, botY2, voidR, tFade2 * fade, true, cxl, cyl, czl);
        }
        GlassDome.shatterEdges(glow, m, g, t, groundRel, seed, fade);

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

    // ================= buraco irregular no céu =================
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

    private void raggedRing(VertexConsumer vc, Matrix4f m, float[] rr, float fade, float redMix) {
        int n = rr.length;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float a0 = i * Mth.TWO_PI / n, a1 = j * Mth.TWO_PI / n;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            quad(vc, m, 1f, 1f - 0.9f * redMix, 1f - 0.9f * redMix, 0.8f * fade,
                    c0 * rr[i], 0f, s0 * rr[i], c0 * (rr[i] + 0.6f), 0f, s0 * (rr[i] + 0.6f),
                    c1 * (rr[j] + 0.6f), 0f, s1 * (rr[j] + 0.6f), c1 * rr[j], 0f, s1 * rr[j]);
        }
    }

    // ================= primitivas =================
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
