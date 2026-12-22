package com.eternaldream.client;

import com.eternaldream.EternalDreamMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Barra de alma (preta com rachaduras brancas), avisos e rachaduras na tela. */
public final class SoulHud {
    public static int level = 0;
    public static boolean collapsing = false;

    private static final Identifier CRACKS = EternalDreamMod.id("textures/effect/cracks.png");

    private SoulHud() {}

    public static void render(DrawContext ctx, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.player.isSpectator()) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        long t = mc.world != null ? mc.world.getTime() : 0;
        float pulse = 0.5f + 0.5f * (float) Math.sin((t + delta) * 0.35f);
        float p = Math.min(1f, level / 100f);

        // degradação: rachaduras na tela crescem com a debilitação; no colapso a tela pulsa em vermelho
        if (p > 0.3f || collapsing) {
            float al = Math.min(0.8f, (p - 0.3f) / 0.7f * 0.55f + (collapsing ? 0.25f * pulse : 0f));
            if (al > 0.01f) {
                com.mojang.blaze3d.systems.RenderSystem.enableBlend();
                com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
                ctx.setShaderColor(1f, collapsing ? 0.4f : 1f, collapsing ? 0.4f : 1f, al);
                ctx.drawTexture(CRACKS, 0, 0, w, h, 0, 0, 512, 512, 512, 512);
                ctx.setShaderColor(1f, 1f, 1f, 1f);
                com.mojang.blaze3d.systems.RenderSystem.disableBlend();
            }
        }
        if (collapsing) ctx.fill(0, 0, w, h, ((int) (45 * pulse) << 24) | 0x600000);

        // barra acima da fome
        int bw = 81, bh = 7, x = w / 2 + 10, y = h - 59;
        int border = collapsing ? (0xFF000000 | ((int) (110 + 145 * pulse) << 16)) : 0xFFB8B8B8;
        ctx.fill(x - 1, y - 1, x + bw + 1, y + bh + 1, border);
        ctx.fill(x, y, x + bw, y + bh, 0xFF2B2B2B);
        int fw = (int) (bw * p);
        ctx.fill(x, y, x + fw, y + bh, 0xFF000000);
        int[] off = {0, 1, 0, -1, 0, 1, 0};
        int n = (int) Math.ceil(p * 10);
        for (int i = 0; i < 10 && i < n; i++) {
            int cx = x + 5 + i * 8 + (i * 5 % 3);
            if (cx + 2 >= x + fw) continue;
            for (int r = 0; r < bh; r++) ctx.fill(cx + off[r], y + r, cx + off[r] + 1, y + r + 1, 0xFFFFFFFF);
            ctx.fill(cx + 1, y + 2, cx + 3, y + 3, 0xB0FFFFFF);
        }

        // escrita de aviso
        String msg = null;
        int rgb = 0xFFFFFF;
        if (collapsing) { msg = "ALMA EM COLAPSO! Use um Totem da Imortalidade!"; rgb = 0xFF4040; }
        else if (level >= 100) { msg = "Alma no limite... mais um golpe e você morre."; rgb = 0xFF6060; }
        else if (level >= 70) { msg = "Sua alma está se desfazendo..."; rgb = 0xD0D0D0; }
        if (msg != null) {
            int alpha = 140 + (int) (115 * pulse);
            ctx.drawCenteredTextWithShadow(mc.textRenderer, Text.literal(msg), w / 2, h - 76, (alpha << 24) | rgb);
        }
    }
}
