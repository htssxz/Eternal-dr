package com.eternaldream;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.*;

/** Barra de alma de cada jogador, salva no mundo. */
public final class SoulData extends PersistentState {
    public final Map<UUID, Integer> level = new HashMap<>();
    public final Set<UUID> collapse = new HashSet<>();

    public static SoulData get(MinecraftServer s) {
        return s.getOverworld().getPersistentStateManager().getOrCreate(SoulData::read, SoulData::new, "eternaldream_soul");
    }

    private static SoulData read(NbtCompound nbt) {
        SoulData d = new SoulData();
        for (String k : nbt.getKeys()) {
            try {
                UUID id = UUID.fromString(k);
                NbtCompound e = nbt.getCompound(k);
                d.level.put(id, e.getInt("lv"));
                if (e.getBoolean("col")) d.collapse.add(id);
            } catch (IllegalArgumentException ignored) {}
        }
        return d;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        for (Map.Entry<UUID, Integer> en : level.entrySet()) {
            NbtCompound e = new NbtCompound();
            e.putInt("lv", en.getValue());
            e.putBoolean("col", collapse.contains(en.getKey()));
            nbt.put(en.getKey().toString(), e);
        }
        return nbt;
    }
}
