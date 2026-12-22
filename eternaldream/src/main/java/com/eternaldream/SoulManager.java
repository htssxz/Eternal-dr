package com.eternaldream;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.UUID;

/** Debilitação: cada golpe gasta a alma. Cheia e usando de novo = colapso (dano até morrer). */
public final class SoulManager {
    public static final int MAX = 100;

    private SoulManager() {}

    private static SoulData data(ServerPlayerEntity p) { return SoulData.get(p.getServer()); }

    public static int level(ServerPlayerEntity p) { return data(p).level.getOrDefault(p.getUuid(), 0); }

    public static boolean collapsing(ServerPlayerEntity p) { return data(p).collapse.contains(p.getUuid()); }

    public static boolean needsRecharge(ServerPlayerEntity p) { return level(p) > 0 || collapsing(p); }

    public static void onCast(ServerPlayerEntity p) {
        SoulData d = data(p);
        UUID id = p.getUuid();
        int lv = d.level.getOrDefault(id, 0);
        if (lv >= MAX) {
            if (d.collapse.add(id))
                p.sendMessage(Text.literal("Sua alma não aguenta mais! Use um Totem da Imortalidade!").formatted(Formatting.DARK_RED), true);
        } else {
            d.level.put(id, Math.min(MAX, lv + EDConfig.SOUL_PER_CAST));
        }
        d.markDirty();
        sync(p);
    }

    public static void recharge(ServerPlayerEntity p) {
        SoulData d = data(p);
        d.level.put(p.getUuid(), 0);
        d.collapse.remove(p.getUuid());
        d.markDirty();
        sync(p);
        p.heal(4.0f);
        p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 1.0f, 1.2f);
        p.getServerWorld().spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.3);
        p.sendMessage(Text.literal("Alma restaurada.").formatted(Formatting.WHITE), true);
    }

    public static void reset(ServerPlayerEntity p) {
        SoulData d = data(p);
        d.level.put(p.getUuid(), 0);
        d.collapse.remove(p.getUuid());
        d.markDirty();
        sync(p);
    }

    public static void sync(ServerPlayerEntity p) {
        PacketByteBuf b = PacketByteBufs.create();
        b.writeInt(level(p));
        b.writeBoolean(collapsing(p));
        ServerPlayNetworking.send(p, EternalDreamMod.SOUL_PACKET, b);
    }

    public static void tick(MinecraftServer server) {
        if (server.getTicks() % EDConfig.COLLAPSE_INTERVAL != 0) return;
        SoulData d = SoulData.get(server);
        if (d.collapse.isEmpty()) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!d.collapse.contains(p.getUuid()) || !p.isAlive()) continue;
            p.damage(p.getServerWorld().getDamageSources().magic(), EDConfig.COLLAPSE_DAMAGE);
            p.getServerWorld().spawnParticles(ParticleTypes.SOUL, p.getX(), p.getY() + 1, p.getZ(), 6, 0.3, 0.6, 0.3, 0.02);
        }
    }
}
