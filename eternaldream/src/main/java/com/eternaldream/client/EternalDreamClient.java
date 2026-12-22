package com.eternaldream.client;

import com.eternaldream.EternalDreamMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class EternalDreamClient implements ClientModInitializer {
    public static KeyBinding CAST_KEY;

    @Override
    public void onInitializeClient() {
        CAST_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.eternaldream.cast", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.eternaldream"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (CAST_KEY.wasPressed()) {
                if (mc.player != null && mc.currentScreen == null)
                    ClientPlayNetworking.send(EternalDreamMod.CAST_PACKET, PacketByteBufs.create());
            }
            ClientSkillState.tick(mc);
        });

        ClientPlayNetworking.registerGlobalReceiver(EternalDreamMod.START_PACKET, (client, handler, buf, sender) -> {
            int id = buf.readInt();
            Vec3d target = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            Vec3d launch = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
            client.execute(() -> ClientSkillState.start(id, target, launch));
        });

        ClientPlayNetworking.registerGlobalReceiver(EternalDreamMod.SOUL_PACKET, (client, handler, buf, sender) -> {
            int lv = buf.readInt();
            boolean col = buf.readBoolean();
            client.execute(() -> { SoulHud.level = lv; SoulHud.collapsing = col; });
        });

        WorldRenderEvents.AFTER_TRANSLUCENT.register(SkillRenderer::render);
        HudRenderCallback.EVENT.register(SoulHud::render);
        HudRenderCallback.EVENT.register(ScreenEffects::render);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { ClientSkillState.clear(); SoulHud.level = 0; SoulHud.collapsing = false; });
    }
}
