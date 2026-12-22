package com.eternaldream;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Integração opcional. O mod funciona sozinho.
 * Se o Epic Fight estiver presente, qualquer skill dele pode chamar
 * SkillManager.tryCast(ServerPlayerEntity) para disparar o golpe.
 */
public final class EpicFightCompat {
    public static boolean present = false;

    public static void init() {
        present = FabricLoader.getInstance().isModLoaded("epicfight");
        if (present) EternalDreamMod.LOGGER.info("Epic Fight detectado: use SkillManager.tryCast() nas skills.");
    }
    private EpicFightCompat() {}
}
