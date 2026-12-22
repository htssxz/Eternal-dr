package com.eternaldream;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EternalDreamMod implements ModInitializer {
    public static final String MOD_ID = "eternaldream";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final Identifier CAST_PACKET = id("cast");   // cliente -> servidor
    public static final Identifier START_PACKET = id("start"); // servidor -> clientes
    public static final Identifier SOUL_PACKET = id("soul");   // servidor -> dono (barra de alma)

    public static SoundEvent ULT_CHARGE;

    public static Identifier id(String path) { return new Identifier(MOD_ID, path); }

    @Override
    public void onInitialize() {
        ULT_CHARGE = Registry.register(Registries.SOUND_EVENT, id("ult_charge"), SoundEvent.of(id("ult_charge")));

        ServerPlayNetworking.registerGlobalReceiver(CAST_PACKET,
                (server, player, handler, buf, sender) -> server.execute(() -> SkillManager.tryCast(player)));
        ServerTickEvents.END_SERVER_TICK.register(SkillManager::tick);
        ServerTickEvents.END_SERVER_TICK.register(SoulManager::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> SkillManager.clear());
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> SoulManager.sync(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> { if (!alive) SoulManager.reset(newP); });

        // Totem da Imortalidade (botão direito) = recarrega a alma
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack st = player.getStackInHand(hand);
            if (!st.isOf(Items.TOTEM_OF_UNDYING) || world.isClient || !(player instanceof ServerPlayerEntity sp))
                return TypedActionResult.pass(st);
            if (!SoulManager.needsRecharge(sp)) {
                sp.sendMessage(Text.literal("Sua alma já está inteira.").formatted(Formatting.GRAY), true);
                return TypedActionResult.pass(st);
            }
            if (!sp.getAbilities().creativeMode) st.decrement(1);
            SoulManager.recharge(sp);
            return TypedActionResult.success(st, false);
        });

        EpicFightCompat.init();
        LOGGER.info("Eternal Dream carregado.");
    }
}
