package com.eternaldream.mixin;

import com.eternaldream.client.ClientSkillState;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.ThreadLocalRandom;

/** Tremor de câmera. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private float yaw;
    @Shadow private float pitch;
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void ed$shake(BlockView area, Entity focused, boolean thirdPerson, boolean inverse, float tickDelta, CallbackInfo ci) {
        float s = ClientSkillState.shake(tickDelta);
        if (s > 0.001f) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            setRotation(yaw + (r.nextFloat() * 2f - 1f) * s, pitch + (r.nextFloat() * 2f - 1f) * s);
        }
    }
}
