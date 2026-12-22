package com.eternaldream;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;

import java.util.*;

/** Lógica do golpe no servidor. */
public final class SkillManager {
    private static final List<Skill> ACTIVE = new ArrayList<>();
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();

    private SkillManager() {}

    public static void clear() { ACTIVE.clear(); COOLDOWN.clear(); }

    /** API pública (use também a partir do Epic Fight). */
    public static boolean tryCast(ServerPlayerEntity p) {
        for (Skill s : ACTIVE) if (s.caster == p) return false;
        ServerWorld w = p.getServerWorld();
        long now = w.getTime();
        Long until = COOLDOWN.get(p.getUuid());
        if (until != null && now < until) {
            p.sendMessage(Text.literal("Eternal Dream recarregando: " + ((until - now) / 20 + 1) + "s")
                    .formatted(Formatting.GRAY), true);
            return false;
        }
        Vec3d target = findTarget(p, w);
        if (target == null) {
            p.sendMessage(Text.literal("Sem alvo no alcance.").formatted(Formatting.RED), true);
            return false;
        }
        if (target.distanceTo(p.getPos()) < 6) {
            p.sendMessage(Text.literal("Alvo muito perto.").formatted(Formatting.RED), true);
            return false;
        }
        COOLDOWN.put(p.getUuid(), now + EDConfig.COOLDOWN_TICKS);
        SoulManager.onCast(p);
        Vec3d launch = SkillTimeline.hand(p.getEyePos(), p.getYaw(), p.getPitch());
        Skill s = new Skill(p, w, target, launch);
        ACTIVE.add(s);
        s.begin();
        return true;
    }

    private static Vec3d findTarget(ServerPlayerEntity p, ServerWorld w) {
        HitResult hit = p.raycast(EDConfig.MAX_RANGE, 1.0f, false);
        Vec3d pos = hit.getPos();
        if (hit.getType() == HitResult.Type.MISS) {
            BlockHitResult down = w.raycast(new RaycastContext(pos, pos.add(0, -48, 0),
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
            if (down.getType() == HitResult.Type.MISS) return null;
            pos = down.getPos();
        }
        return pos;
    }

    public static void tick(MinecraftServer server) {
        Iterator<Skill> it = ACTIVE.iterator();
        while (it.hasNext()) {
            if (it.next().tick()) it.remove();
        }
    }

    private static void sound(ServerWorld w, Vec3d p, SoundEvent e, float vol, float pitch) {
        w.playSound(null, p.x, p.y, p.z, e, SoundCategory.PLAYERS, vol, pitch);
    }

    private static final class Skill {
        final ServerPlayerEntity caster;
        final ServerWorld world;
        final Vec3d target, launch;
        int age = 0;
        int nextBeat = 0;
        final List<FallingBlockEntity> flying = new ArrayList<>();

        Skill(ServerPlayerEntity c, ServerWorld w, Vec3d t, Vec3d l) { caster = c; world = w; target = t; launch = l; }

        void begin() {
            for (ServerPlayerEntity pl : world.getPlayers()) {
                if (pl.squaredDistanceTo(caster) < 160 * 160 || pl.squaredDistanceTo(target) < 160 * 160) {
                    PacketByteBuf b = PacketByteBufs.create();
                    b.writeInt(caster.getId());
                    b.writeDouble(target.x); b.writeDouble(target.y); b.writeDouble(target.z);
                    b.writeDouble(launch.x); b.writeDouble(launch.y); b.writeDouble(launch.z);
                    ServerPlayNetworking.send(pl, EternalDreamMod.START_PACKET, b);
                }
            }
            // congela o personagem durante a cutscene e dá resistência
            caster.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, SkillTimeline.CUTSCENE_END, 9, false, false, false));
            caster.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, SkillTimeline.IMPACT + 20, 4, false, false, false));
            Vec3d c = caster.getPos();
            sound(world, c, SoundEvents.BLOCK_BEACON_ACTIVATE, 2.0f, 0.6f);
            sound(world, c, SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, 2.5f, 0.7f);
        }

        void cancel() {
            caster.removeStatusEffect(StatusEffects.SLOWNESS);
            caster.removeStatusEffect(StatusEffects.RESISTANCE);
            vanishDebris();
        }

        void vanishDebris() {
            for (FallingBlockEntity fb : flying) {
                if (fb.isRemoved()) continue;
                world.spawnParticles(ParticleTypes.LARGE_SMOKE, fb.getX(), fb.getY(), fb.getZ(), 2, 0.2, 0.2, 0.2, 0.01);
                fb.discard();
            }
            flying.clear();
        }

        boolean tick() {
            if (!caster.isAlive() || caster.isRemoved() || caster.getServerWorld() != world) { cancel(); return true; }
            float yaw = caster.getYaw(), pitch = caster.getPitch();
            Vec3d hand = SkillTimeline.hand(caster.getEyePos(), yaw, pitch);

            // marca de alvo no chão: anel de fumaça
            if (age >= SkillTimeline.RETICLE_START && age < SkillTimeline.IMPACT && age % 8 == 0) {
                double r = EDConfig.CRATER_RADIUS + 3;
                for (int i = 0; i < 28; i++) {
                    double a = i * Math.PI * 2 / 28;
                    world.spawnParticles(ParticleTypes.SMOKE, target.x + Math.cos(a) * r, target.y + 0.2,
                            target.z + Math.sin(a) * r, 1, 0, 0.1, 0, 0.01);
                }
            }

            Vec3d eye = caster.getEyePos();
            if (age >= SkillTimeline.HAND_WHITE && age < SkillTimeline.FUSE) {
                Vec3d wp = SkillTimeline.orbPos(eye, yaw, pitch, age, false);
                world.spawnParticles(ParticleTypes.END_ROD, wp.x, wp.y, wp.z, 2, 0.25, 0.25, 0.25, 0.02);
                if (age % 2 == 0)
                    world.spawnParticles(ParticleTypes.REVERSE_PORTAL, hand.x, hand.y, hand.z, 6, 1.5, 1.5, 1.5, 0.1);
                if (age >= SkillTimeline.DARK_START) {
                    Vec3d d = SkillTimeline.orbPos(eye, yaw, pitch, age, true);
                    world.spawnParticles(ParticleTypes.SQUID_INK, d.x, d.y, d.z, 3, 0.3, 0.3, 0.3, 0.01);
                    world.spawnParticles(ParticleTypes.DRAGON_BREATH, d.x, d.y, d.z, 2, 0.3, 0.3, 0.3, 0.01);
                }
            }
            if (age == SkillTimeline.HAND_WHITE) sound(world, hand, SoundEvents.BLOCK_BEACON_POWER_SELECT, 2.0f, 1.3f);
            if (age == SkillTimeline.DARK_START) sound(world, hand, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.2f, 0.5f);
            if (age == SkillTimeline.SPIN_START) {
                sound(world, hand, SoundEvents.ENTITY_WARDEN_ROAR, 2.0f, 0.6f);
                sound(world, hand, SoundEvents.BLOCK_BEACON_ACTIVATE, 2.0f, 0.5f);
            }
            if (age >= SkillTimeline.DARK_START && age < SkillTimeline.FUSE) {
                float u = (age - SkillTimeline.DARK_START) / (float) (SkillTimeline.FUSE - SkillTimeline.DARK_START);
                if (age >= nextBeat) {   // coração batendo cada vez mais rápido
                    sound(world, hand, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 3.0f, 0.8f + 0.5f * u);
                    nextBeat = age + Math.max(6, (int) (26 - 20 * u));
                }
                if (age >= SkillTimeline.SPIN_START && age % 5 == 0)
                    sound(world, hand, SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 1.5f, 0.5f + 1.3f * u);
            }
            if (age == SkillTimeline.FUSE) {
                world.spawnParticles(ParticleTypes.FLASH, hand.x, hand.y, hand.z, 1, 0, 0, 0, 0);
                world.spawnParticles(ParticleTypes.END_ROD, hand.x, hand.y, hand.z, 70, 0.2, 0.2, 0.2, 0.45);
                world.spawnParticles(ParticleTypes.SQUID_INK, hand.x, hand.y, hand.z, 50, 0.2, 0.2, 0.2, 0.35);
                sound(world, hand, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.0f, 2.0f);
                sound(world, hand, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 2.0f, 1.6f);
                sound(world, hand, SoundEvents.BLOCK_BEACON_POWER_SELECT, 2.0f, 0.5f);
            }
            if (age > SkillTimeline.FUSE && age < SkillTimeline.LAUNCH) {
                world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, hand.x, hand.y, hand.z, 6, 0.8, 0.8, 0.8, 0.3);
                world.spawnParticles(ParticleTypes.SQUID_INK, hand.x, hand.y, hand.z, 3, 0.6, 0.6, 0.6, 0.02);
            }
            if (age == SkillTimeline.LAUNCH) {
                caster.swingHand(Hand.MAIN_HAND, true);
                world.spawnParticles(ParticleTypes.SONIC_BOOM, hand.x, hand.y, hand.z, 1, 0, 0, 0, 0);
                sound(world, hand, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 3.0f, 0.6f);
                sound(world, hand, SoundEvents.ITEM_TRIDENT_RIPTIDE_3, 3.0f, 0.6f);
            }
            if (age > SkillTimeline.LAUNCH && age < SkillTimeline.IMPACT) {
                double t = (age - SkillTimeline.LAUNCH) / (double) (SkillTimeline.IMPACT - SkillTimeline.LAUNCH);
                Vec3d p = SkillTimeline.arc(launch, target, t);
                world.spawnParticles(ParticleTypes.SQUID_INK, p.x, p.y, p.z, 6, 0.6, 0.6, 0.6, 0.02);
                world.spawnParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 5, 0.6, 0.6, 0.6, 0.03);
                world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 3, 0.5, 0.5, 0.5, 0.02);
                if (age % 5 == 0) sound(world, p, SoundEvents.BLOCK_BEACON_AMBIENT, 4.0f, 0.5f);
            }
            if (age == SkillTimeline.IMPACT) {
                impact();
            }
            if (age == SkillTimeline.IMPACT + 30) vanishDebris();
            age++;
            return age > SkillTimeline.IMPACT + 31;
        }

        void impact() {
            Vec3d c = target;
            int R = EDConfig.CRATER_RADIUS;
            sound(world, c, SoundEvents.ENTITY_GENERIC_EXPLODE, 6.0f, 0.5f);
            sound(world, c, SoundEvents.ENTITY_GENERIC_EXPLODE, 6.0f, 0.35f);
            sound(world, c, SoundEvents.ENTITY_DRAGON_FIREBALL_EXPLODE, 6.0f, 0.5f);
            sound(world, c, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 6.0f, 0.6f);
            sound(world, c, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 6.0f, 0.5f);
            sound(world, c, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 10.0f, 0.5f);

            world.spawnParticles(ParticleTypes.FLASH, c.x, c.y + 1, c.z, 3, 1, 1, 1, 0);
            for (int i = 0; i < 6; i++)
                world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x + (i - 3) * 1.5, c.y + 1, c.z + (i % 2) * 2, 1, 0, 0, 0, 0);
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 2, c.z, 80, 4, 2, 4, 0.12);
            world.spawnParticles(ParticleTypes.SQUID_INK, c.x, c.y + 2, c.z, 80, 3, 3, 3, 0.2);
            world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y + 1, c.z, 80, 3, 2, 3, 0.25);
            // onda de choque radial
            for (int ring = 0; ring < 4; ring++) {
                double r = 1 + ring * 2;
                for (int i = 0; i < 48; i++) {
                    double a = i * Math.PI * 2 / 48;
                    world.spawnParticles(ParticleTypes.CLOUD, c.x + Math.cos(a) * r, c.y + 0.6, c.z + Math.sin(a) * r,
                            0, Math.cos(a), 0.05, Math.sin(a), 0.9 + ring * 0.25);
                }
            }

            if (EDConfig.DESTROY_BLOCKS) dig(BlockPos.ofFloored(c), R);

            Box box = new Box(c, c).expand(R * 1.8);
            for (Entity e : world.getOtherEntities(caster, box, en -> en instanceof LivingEntity && en.isAlive())) {
                double d = e.getPos().distanceTo(c);
                double f = 1 - Math.min(1, d / (R * 1.8));
                float dmg = (float) (EDConfig.DAMAGE * (0.25 + 0.75 * f));
                e.damage(world.getDamageSources().explosion(caster, caster), dmg);
                Vec3d dir = e.getPos().subtract(c).multiply(1, 0, 1).normalize();
                e.addVelocity(dir.x * 1.6 * f, 0.8 + f, dir.z * 1.6 * f);
                e.velocityModified = true;
            }
        }

        void dig(BlockPos c, int R) {
            Random rnd = world.random;
            double ys = 1.4; // achatamento: cratera em formato de tigela
            int yr = (int) Math.ceil(R / ys);
            List<BlockPos> removed = new ArrayList<>();
            BlockPos.Mutable m = new BlockPos.Mutable();
            for (int dx = -R; dx <= R; dx++)
                for (int dz = -R; dz <= R; dz++)
                    for (int dy = -yr; dy <= yr; dy++) {
                        double d2 = dx * dx + dz * dz + (dy * ys) * (dy * ys);
                        if (d2 > R * R) continue;
                        m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                        BlockState st = world.getBlockState(m);
                        if (st.isAir() || st.getHardness(world, m) < 0) continue;
                        removed.add(m.toImmutable());
                    }
            Set<BlockPos> removedSet = new HashSet<>(removed);
            Collections.shuffle(removed, new java.util.Random(rnd.nextLong()));
            int debris = 0;
            for (BlockPos p : removed) {
                BlockState st = world.getBlockState(p);
                if (debris < EDConfig.MAX_DEBRIS && rnd.nextFloat() < 0.1f && !st.hasBlockEntity()
                        && st.getFluidState().isEmpty() && st.isFullCube(world, p)) {
                    FallingBlockEntity fb = FallingBlockEntity.spawnFromBlock(world, p, st);
                    fb.dropItem = false;
                    flying.add(fb);
                    Vec3d out = new Vec3d(p.getX() - c.getX(), 0, p.getZ() - c.getZ()).normalize();
                    fb.setVelocity(out.x * 0.9 + (rnd.nextDouble() - 0.5) * 0.5,
                            0.9 + rnd.nextDouble() * 0.9,
                            out.z * 0.9 + (rnd.nextDouble() - 0.5) * 0.5);
                    debris++;
                } else {
                    world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                }
            }
            // paredes e chão da cratera ficam queimados
            Set<BlockPos> shell = new HashSet<>();
            for (BlockPos p : removed)
                for (Direction d : Direction.values()) {
                    BlockPos n = p.offset(d);
                    if (!removedSet.contains(n)) shell.add(n);
                }
            for (BlockPos n : shell) {
                BlockState st = world.getBlockState(n);
                if (st.isAir() || st.hasBlockEntity() || st.getHardness(world, n) < 0
                        || !st.getFluidState().isEmpty() || !st.isSolidBlock(world, n)) continue;
                float r = rnd.nextFloat();
                if (r < 0.40f) world.setBlockState(n, Blocks.BLACKSTONE.getDefaultState(), Block.NOTIFY_LISTENERS);
                else if (r < 0.55f) world.setBlockState(n, Blocks.COBBLED_DEEPSLATE.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
    }
}
