package com.eternaldream.client;

import com.eternaldream.EternalDreamMod;
import com.eternaldream.SkillTimeline;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/** Estado do golpe no cliente (animações, flash, tremor, cutscene). */
public final class ClientSkillState {
    public static final class Cast {
        public final int caster;
        public final Vec3d target, launch;
        public int age = 0;
        Cast(int c, Vec3d t, Vec3d l) { caster = c; target = t; launch = l; }
    }

    private static final Map<Integer, Cast> CASTS = new HashMap<>();
    public static float flash = 0f;
    public static int impactAge = -1;
    public static float impactPower = 0f;
    private static boolean cutscene = false;
    private static Perspective saved = null;

    private ClientSkillState() {}

    public static void start(int id, Vec3d target, Vec3d launch) {
        CASTS.put(id, new Cast(id, target, launch));
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && mc.player.getId() == id && EternalDreamMod.ULT_CHARGE != null)
            mc.getSoundManager().play(PositionedSoundInstance.master(EternalDreamMod.ULT_CHARGE, 1.0f, 1.0f));
    }
    public static Collection<Cast> all() { return CASTS.values(); }
    public static Cast get(int id) { return CASTS.get(id); }

    public static Cast local() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player == null ? null : CASTS.get(mc.player.getId());
    }

    public static void clear() {
        CASTS.clear();
        flash = 0;
        impactAge = -1;
        endCutscene(MinecraftClient.getInstance());
    }

    private static void endCutscene(MinecraftClient mc) {
        if (cutscene && mc != null && mc.options != null)
            mc.options.setPerspective(saved != null ? saved : Perspective.FIRST_PERSON);
        cutscene = false;
    }

    private static float proximity(MinecraftClient mc, Vec3d p) {
        if (mc.player == null) return 0;
        return (float) MathHelper.clamp(1.0 - mc.player.getPos().distanceTo(p) / 90.0, 0, 1);
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world == null || mc.player == null) { clear(); return; }

        Iterator<Cast> it = CASTS.values().iterator();
        while (it.hasNext()) {
            Cast c = it.next();
            c.age++;
            boolean mine = c.caster == mc.player.getId();
            if (c.age == SkillTimeline.FUSE && mine) flash = Math.max(flash, 0.9f);
            if (c.age == SkillTimeline.LAUNCH && mine) flash = Math.max(flash, 0.35f);
            if (c.age == SkillTimeline.IMPACT) {
                float p = proximity(mc, c.target);
                if (p > 0.02f) {
                    impactPower = p;
                    impactAge = 0;
                    flash = Math.max(flash, 0.4f + 0.6f * p);
                }
            }
            if (c.age > SkillTimeline.END_FX) it.remove();
        }

        // cutscene: câmera de frente (zoom nas mãos) até a fusão, depois por trás para ver o lançamento
        Cast lc = local();
        Perspective want = null;
        if (lc != null && lc.age < SkillTimeline.CUTSCENE_END)
            want = lc.age < SkillTimeline.FUSE ? Perspective.THIRD_PERSON_FRONT : Perspective.THIRD_PERSON_BACK;
        if (want != null) {
            if (!cutscene) { saved = mc.options.getPerspective(); cutscene = true; }
            if (mc.options.getPerspective() != want) mc.options.setPerspective(want);
        } else if (cutscene) {
            endCutscene(mc);
        }

        if (impactAge >= 0) { impactAge++; if (impactAge > 200) impactAge = -1; }
        flash = Math.max(0f, flash - 0.05f);
    }

    /** Intensidade do tremor de câmera, em graus. */
    public static float shake(float delta) {
        float s = 0f;
        Cast c = local();
        if (c != null) {
            float a = c.age + delta;
            if (a >= 10 && a < SkillTimeline.FUSE) {   // tremor cresce durante todo o preparo
                float u = (a - 10) / (float) (SkillTimeline.FUSE - 10);
                s = Math.max(s, 0.08f + 1.5f * u * u);
            }
            if (a >= SkillTimeline.FUSE && a < SkillTimeline.FUSE + 6)
                s = Math.max(s, 2.0f * (1 - (a - SkillTimeline.FUSE) / 6f));
            if (a >= SkillTimeline.LAUNCH && a < SkillTimeline.LAUNCH + 8)
                s = Math.max(s, 1.5f * (1 - (a - SkillTimeline.LAUNCH) / 8f));
        }
        if (impactAge >= 0) {
            float ia = impactAge + delta;
            s = Math.max(s, impactPower * 9f * (float) Math.exp(-ia / 25f));
        }
        return s;
    }

    /** Multiplicador do FOV: aproxima nas mãos durante o preparo. */
    public static float zoom(float delta) {
        Cast c = local();
        if (c == null) return 1f;
        float a = c.age + delta;
        if (a >= SkillTimeline.FUSE + 10) return 1f;
        float z = 1f - 0.5f * SkillTimeline.ease(a / 30f)
                - 0.1f * SkillTimeline.ease((a - SkillTimeline.SPIN_START) / (SkillTimeline.FUSE - SkillTimeline.SPIN_START));
        if (a > SkillTimeline.FUSE) z = MathHelper.lerp(SkillTimeline.ease((a - SkillTimeline.FUSE) / 10f), z, 1f);
        return z;
    }

    /** Escuridão do mundo (0 a 0,92): cresce até quase 100% na fusão. */
    public static float darkness(float delta) {
        Cast c = local();
        if (c == null) return 0f;
        float a = c.age + delta;
        if (a < SkillTimeline.FUSE)
            return 0.92f * (float) Math.pow(SkillTimeline.clamp01((a - 5f) / (SkillTimeline.FUSE - 10f)), 1.5);
        return 0.92f * (1f - SkillTimeline.clamp01((a - SkillTimeline.FUSE) / 14f));
    }
}
