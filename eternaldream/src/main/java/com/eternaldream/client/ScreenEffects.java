package com.eternaldream.client;

import com.eternaldream.EternalDreamMod;
import com.eternaldream.SkillTimeline;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static com.eternaldream.SkillTimeline.*;

/** Efeitos de tela: letterbox, vinheta, flash, poeira e rachaduras (PNGs). */
public final class ScreenEffects {
    private static final Identifier VIGNETTE = tex("vignette");
    private static final Identifier DUST = tex("dust");
    private static final Identifier CRACKS = tex("cracks");

    private ScreenEffects() {}

    private static Identifier tex(String n) { return EternalDreamMod.id("textures/effect/" + n + ".png"); }

    public static void render(DrawContext ctx, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();

        ClientSkillState.Cast lc = ClientSkillState.local();
        if (lc != null) {
            float a = lc.age + delta;
            int end = CUTSCENE_END + 10;
            if (a < end) {
                float k = Math.min(clamp01(a / 10f), clamp01((end - a) / 10f));
                int bar = (int) (h * 0.13f * k);
                ctx.fill(0, 0, w, bar, 0xFF000000);
                ctx.fill(0, h - bar, w, h, 0xFF000000);
            }
            float va = a < LAUNCH ? clamp01((a - 10f) / (FUSE - 10f)) * 0.85f : 0.85f * (1f - clamp01((a - LAUNCH) / 20f));
            drawFull(ctx, VIGNETTE, va, w, h);

            if (a >= FUSE && a < FUSE + 45) {
                float al = Math.min(clamp01((a - FUSE) / 6f), clamp01((FUSE + 45 - a) / 12f));
                int alpha = Math.max(4, (int) (al * 255));
                ctx.getMatrices().push();
                ctx.getMatrices().translate(w / 2f, h * 0.40f, 0);
                ctx.getMatrices().scale(3f, 3f, 1f);
                ctx.drawCenteredTextWithShadow(mc.textRenderer, Text.literal("ETERNAL DREAM"), 0, 0, (alpha << 24) | 0xE8D8FF);
                ctx.getMatrices().pop();
            }
        }

        if (ClientSkillState.flash > 0.01f) {
            int alpha = (int) (Math.min(1f, ClientSkillState.flash) * 255);
            ctx.fill(0, 0, w, h, (alpha << 24) | 0xFFFFFF);
        }

        if (ClientSkillState.impactAge >= 0) {
            float ia = ClientSkillState.impactAge + delta;
            float p = ClientSkillState.impactPower;
            // poeira cobre a tela e some devagar, revelando a destruição
            float dustA = p * (1f - clamp01((ia - 10f) / 150f)) * clamp01(ia / 4f);
            float scale = 1f + ia / 400f;
            ctx.getMatrices().push();
            ctx.getMatrices().translate(w / 2f, h / 2f, 0);
            ctx.getMatrices().scale(scale, scale, 1f);
            ctx.getMatrices().translate(-w / 2f, -h / 2f, 0);
            drawFull(ctx, DUST, dustA, w, h);
            ctx.getMatrices().pop();
            // rachaduras surgem no impacto e somem mais devagar ainda
            float crackA = p * clamp01(ia / 2f) * (1f - clamp01((ia - 40f) / 150f));
            drawFull(ctx, CRACKS, crackA, w, h);
        }
    }

    private static void drawFull(DrawContext ctx, Identifier tex, float alpha, int w, int h) {
        if (alpha <= 0.003f) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        ctx.setShaderColor(1f, 1f, 1f, Math.min(1f, alpha));
        ctx.drawTexture(tex, 0, 0, w, h, 0, 0, 512, 512, 512, 512);
        ctx.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }
}
