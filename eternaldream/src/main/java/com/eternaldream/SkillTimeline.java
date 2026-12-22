package com.eternaldream;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Linha do tempo (em ticks) compartilhada entre servidor e cliente. */
public final class SkillTimeline {
    public static final int HAND_WHITE = 20;    // esfera branca nasce na mão direita
    public static final int RETICLE_START = 45; // mira preta aparece
    public static final int DARK_START = 70;    // esfera preta nasce na mão esquerda
    public static final int SPIN_START = 120;   // as duas saem das mãos e giram (yin-yang)
    public static final int FUSE = 190;         // fusão (fim da música, ~9,5 s)
    public static final int LAUNCH = 205;       // lançamento
    public static final int IMPACT = 245;       // explosão
    public static final int CUTSCENE_END = LAUNCH + 25;
    public static final int END_FX = IMPACT + 200;

    private SkillTimeline() {}

    public static float clamp01(float v) { return MathHelper.clamp(v, 0f, 1f); }
    public static float ease(float t) { t = clamp01(t); return t * t * (3 - 2 * t); }

    public static Vec3d look(float yaw, float pitch) { return Vec3d.fromPolar(pitch, yaw); }

    public static Vec3d right(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vec3d(-Math.cos(r), 0, -Math.sin(r));
    }

    /** Posição da esfera na frente do personagem. */
    public static Vec3d hand(Vec3d eye, float yaw, float pitch) {
        return eye.add(look(yaw, pitch).multiply(1.8)).add(right(yaw).multiply(0.3)).add(0, -0.35, 0);
    }

    public static Vec3d rightHand(Vec3d eye, float yaw, float pitch) {
        return eye.add(look(yaw, pitch).multiply(1.1)).add(right(yaw).multiply(0.42)).add(0, -0.4, 0);
    }

    public static Vec3d leftHand(Vec3d eye, float yaw, float pitch) {
        return eye.add(look(yaw, pitch).multiply(1.1)).add(right(yaw).multiply(-0.42)).add(0, -0.4, 0);
    }

    /** Esfera (branca ou preta): na mão, depois girando uma em volta da outra até a fusão. */
    public static Vec3d orbPos(Vec3d eye, float yaw, float pitch, float a, boolean dark) {
        Vec3d base = dark ? leftHand(eye, yaw, pitch) : rightHand(eye, yaw, pitch);
        if (a < SPIN_START) return base;
        float u = clamp01((a - SPIN_START) / (float) (FUSE - SPIN_START));
        Vec3d r = right(yaw), l = look(yaw, pitch), up = r.crossProduct(l);
        double ang = (dark ? Math.PI : 0) + u * u * Math.PI * 10;   // gira cada vez mais rápido
        double rad = 1.1 * (1 - u * u * u) + 0.1;
        Vec3d orbit = hand(eye, yaw, pitch).add(r.multiply(Math.cos(ang) * rad)).add(up.multiply(Math.sin(ang) * rad));
        return base.lerp(orbit, ease((a - SPIN_START) / 12f));
    }

    /** Arco do lançamento: sobe no ar e cai no alvo. t de 0 a 1. */
    public static Vec3d arc(Vec3d from, Vec3d to, double t) {
        double h = Math.max(10.0, from.distanceTo(to) * 0.35);
        return from.lerp(to, t).add(0, 4 * h * t * (1 - t), 0);
    }
}
