package com.eternaldream.mixin;

import com.eternaldream.SkillTimeline;
import com.eternaldream.client.ClientSkillState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static com.eternaldream.SkillTimeline.*;

/** Animação própria: braços levantados segurando a esfera e arremesso. */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
    @Shadow public ModelPart rightArm;
    @Shadow public ModelPart leftArm;
    @Shadow public ModelPart body;

    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void ed$pose(LivingEntity entity, float limb, float limbDist, float anim, float headYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof PlayerEntity)) return;
        ClientSkillState.Cast c = ClientSkillState.get(entity.getId());
        if (c == null || c.age >= CUTSCENE_END) return;
        float a = c.age + MinecraftClient.getInstance().getTickDelta();
        float pr = headPitch * 0.017453292f;

        if (a < LAUNCH) {
            float rt = ease((a - (HAND_WHITE - 12)) / 12f);   // braço direito sobe com a esfera branca
            if (rt > 0f) {
                rightArm.pitch = MathHelper.lerp(rt, rightArm.pitch, -1.45f + pr);
                rightArm.yaw = MathHelper.lerp(rt, rightArm.yaw, -0.1f);
                rightArm.roll = MathHelper.lerp(rt, rightArm.roll, 0f);
            }
            float lt = ease((a - (DARK_START - 12)) / 12f);   // braço esquerdo sobe com a esfera preta
            if (lt > 0f) {
                leftArm.pitch = MathHelper.lerp(lt, leftArm.pitch, -1.45f + pr);
                leftArm.yaw = MathHelper.lerp(lt, leftArm.yaw, 0.1f);
                leftArm.roll = MathHelper.lerp(lt, leftArm.roll, 0f);
            }
            body.pitch = -0.12f * ease((a - 10f) / (FUSE - 10f));   // arqueia para trás juntando poder
        } else {
            float t = clamp01((a - LAUNCH) / 12f);
            rightArm.pitch = MathHelper.lerp(ease(t), -2.6f, -1.0f) + pr;
            rightArm.yaw = -0.1f;
            leftArm.pitch = -1.2f + pr;
            leftArm.yaw = 0.6f;
            // inclina o corpo para frente ao arremessar e volta devagar
            body.pitch = 0.55f * ease((a - LAUNCH) / 4f) * (1f - ease((a - LAUNCH - 4f) / 18f)) - 0.12f * (1f - ease((a - LAUNCH) / 4f));
        }
    }
}
