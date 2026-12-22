package com.eternaldream.client;

import com.eternaldream.EternalDreamMod;
import com.eternaldream.EDConfig;
import com.eternaldream.SkillTimeline;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import static com.eternaldream.SkillTimeline.*;

/** Desenha esferas, rastro, mira gigante e anéis de impacto no mundo. */
public final class SkillRenderer {
    private static final Identifier ORB_GLOW = tex("orb_glow");
    private static final Identifier ORB_DARK = tex("orb_dark");
    private static final Identifier ORB_FUSED = tex("orb_fused");
    private static final Identifier RETICLE = tex("reticle");
    private static final Identifier RING = tex("ring");
    private static final Identifier BLACK = tex("black");

    private SkillRenderer() {}

    private static Identifier tex(String n) { return EternalDreamMod.id("textures/effect/" + n + ".png"); }

    public static void render(WorldRenderContext ctx) {
        if (ClientSkillState.all().isEmpty()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        MatrixStack ms = ctx.matrixStack();
        Camera cam = ctx.camera();
        float d = ctx.tickDelta();
        float dk = ClientSkillState.darkness(d);   // escuridão no mundo (as esferas ficam por cima)
        if (dk > 0.003f) {
            Vec3d fwd = SkillTimeline.look(cam.getYaw(), cam.getPitch());
            drawBillboard(ms, cam, cam.getPos().add(fwd.multiply(0.3)), 4f, BLACK, 1f, 1f, 1f, dk, false);
        }
        for (ClientSkillState.Cast c : ClientSkillState.all()) renderCast(mc, ms, cam, d, c);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static void renderCast(MinecraftClient mc, MatrixStack ms, Camera cam, float d, ClientSkillState.Cast c) {
        float a = c.age + d;
        Entity e = mc.world.getEntityById(c.caster);
        Vec3d hand = c.launch;
        Vec3d eye = c.launch;
        float yaw = 0, pitch = 0;
        boolean hasCaster = e != null;
        if (hasCaster) {
            yaw = e.getYaw(d);
            pitch = e.getPitch(d);
            eye = e.getLerpedPos(d).add(0, e.getStandingEyeHeight(), 0);
            hand = SkillTimeline.hand(eye, yaw, pitch);
        }

        // ---- mira preta gigante no chão ----
        if (a >= RETICLE_START && a < IMPACT + 20) {
            float fadeIn = clamp01((a - RETICLE_START) / 10f);
            float fadeOut = 1f - clamp01((a - IMPACT) / 20f);
            float al = fadeIn * fadeOut;
            float size = (EDConfig.CRATER_RADIUS + 3) * 2f;
            Vec3d g = c.target.add(0, 0.15, 0);
            drawGround(ms, cam, g, size, a * 1.5f, RETICLE, 1, 1, 1, 0.95f * al, false);
            float t = clamp01((a - RETICLE_START) / (float) (IMPACT - RETICLE_START));
            float conv = size * (1.6f - 1.05f * t * t);
            drawGround(ms, cam, g.add(0, 0.03, 0), conv, -a * 2f, RING, 0.12f, 0f, 0.2f, 0.95f * al, false);
        }

        // ---- esferas ----
        if (a < LAUNCH && hasCaster) {
            if (a < FUSE) {
                float u = clamp01((a - SPIN_START) / (float) (FUSE - SPIN_START));
                float wob = 1f + 0.06f * (float) Math.sin(a * 0.8f);
                if (a >= HAND_WHITE) {
                    float ws = (0.2f + 0.45f * ease((a - HAND_WHITE) / 50f) + 0.95f * u * u) * wob;
                    Vec3d wp = SkillTimeline.orbPos(eye, yaw, pitch, a, false);
                    drawBillboard(ms, cam, wp, ws * 2.6f, ORB_GLOW, 0.6f, 0.8f, 1f, 0.55f, true);
                    drawBillboard(ms, cam, wp, ws * 1.2f, ORB_GLOW, 1f, 1f, 1f, 1f, true);
                }
                if (a >= DARK_START) {
                    float ds = (0.2f + 0.45f * ease((a - DARK_START) / 50f) + 0.95f * u * u) * wob;
                    Vec3d dp = SkillTimeline.orbPos(eye, yaw, pitch, a, true);
                    drawBillboard(ms, cam, dp, ds * 3.5f, ORB_GLOW, 0.55f, 0.15f, 1f, 0.4f, true);
                    drawBillboard(ms, cam, dp, ds * 2.2f, ORB_DARK, 1f, 1f, 1f, 1f, false);
                }
                if (u > 0.4f) drawBillboard(ms, cam, hand, 3.5f * u, ORB_GLOW, 0.8f, 0.6f, 1f, 0.35f * u, true);
            } else {
                float fs = 1.6f + 0.9f * ease((a - FUSE) / 15f);
                fs *= 1f + 0.05f * (float) Math.sin(a * 1.2f);
                drawFused(ms, cam, hand, fs, 1f);
            }
        } else if (a >= LAUNCH && a < IMPACT) {
            float t = (a - LAUNCH) / (float) (IMPACT - LAUNCH);
            Vec3d p = SkillTimeline.arc(c.launch, c.target, t);
            float size = 2.6f + 0.8f * t;
            for (int k = 8; k >= 1; k--) {
                float tt = Math.max(0f, t - k * 0.012f);
                Vec3d pk = SkillTimeline.arc(c.launch, c.target, tt);
                drawBillboard(ms, cam, pk, size * (1f - k * 0.09f) * 2f, ORB_GLOW, 0.55f, 0.25f, 1f, 0.5f - k * 0.05f, true);
            }
            drawFused(ms, cam, p, size, 1f);
        } else if (a >= IMPACT) {
            float ia = a - IMPACT;
            Vec3d g = c.target.add(0, 0.2, 0);
            if (ia < 30) drawGround(ms, cam, g, 4 + ia * 3.2f, 0, RING, 0.9f, 0.8f, 1f, 1f - ia / 30f, true);
            if (ia < 40) drawGround(ms, cam, g.add(0, 0.02, 0), 4 + ia * 2.2f, 0, RING, 0.1f, 0f, 0.2f, 1f - ia / 40f, false);
            if (ia < 14) drawBillboard(ms, cam, c.target.add(0, 2, 0), 10 + ia * 1.5f, ORB_GLOW, 1f, 0.95f, 1f, 1f - ia / 14f, true);
        }
    }

    private static void drawFused(MatrixStack ms, Camera cam, Vec3d p, float s, float alpha) {
        drawBillboard(ms, cam, p, s * 3.0f, ORB_GLOW, 0.6f, 0.2f, 1f, 0.55f * alpha, true);
        drawBillboard(ms, cam, p, s * 2.0f, ORB_FUSED, 1f, 1f, 1f, alpha, false);
    }

    private static void drawBillboard(MatrixStack ms, Camera cam, Vec3d pos, float size, Identifier tex,
                                      float r, float g, float b, float a, boolean additive) {
        if (a <= 0.003f) return;
        Vec3d cp = cam.getPos();
        ms.push();
        ms.translate(pos.x - cp.x, pos.y - cp.y, pos.z - cp.z);
        ms.multiply(cam.getRotation());
        Matrix4f m = ms.peek().getPositionMatrix();
        float h = size / 2f;
        begin(tex, additive);
        BufferBuilder buf = Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        buf.vertex(m, -h, -h, 0).texture(0, 1).color(r, g, b, a).next();
        buf.vertex(m, h, -h, 0).texture(1, 1).color(r, g, b, a).next();
        buf.vertex(m, h, h, 0).texture(1, 0).color(r, g, b, a).next();
        buf.vertex(m, -h, h, 0).texture(0, 0).color(r, g, b, a).next();
        Tessellator.getInstance().draw();
        ms.pop();
    }

    private static void drawGround(MatrixStack ms, Camera cam, Vec3d pos, float size, float rotDeg, Identifier tex,
                                   float r, float g, float b, float a, boolean additive) {
        if (a <= 0.003f) return;
        Vec3d cp = cam.getPos();
        ms.push();
        ms.translate(pos.x - cp.x, pos.y - cp.y, pos.z - cp.z);
        Matrix4f m = ms.peek().getPositionMatrix();
        float h = size / 2f;
        double rad = Math.toRadians(rotDeg);
        float cs = (float) Math.cos(rad), sn = (float) Math.sin(rad);
        float[][] c = {{-h, -h, 0, 0}, {h, -h, 1, 0}, {h, h, 1, 1}, {-h, h, 0, 1}};
        begin(tex, additive);
        BufferBuilder buf = Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        for (float[] v : c) {
            float x = v[0] * cs - v[1] * sn;
            float z = v[0] * sn + v[1] * cs;
            buf.vertex(m, x, 0, z).texture(v[2], v[3]).color(r, g, b, a).next();
        }
        Tessellator.getInstance().draw();
        ms.pop();
    }

    private static void begin(Identifier tex, boolean additive) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        RenderSystem.setShaderTexture(0, tex);
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        if (additive) RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        else RenderSystem.defaultBlendFunc();
    }
}
