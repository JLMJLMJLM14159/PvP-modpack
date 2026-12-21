package com.breachpoint.arena;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** Arenas and the lobby, saved with the overworld so they travel with the template world. */
public final class ArenaStore extends SavedData {
    private static final String KEY = "breachpoint_arenas";
    private final Map<String, Arena> arenas = new TreeMap<>();
    private Spawn lobby;

    public static ArenaStore get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(ArenaStore::new, ArenaStore::load), KEY);
    }

    public Optional<Arena> arena(String name) { return Optional.ofNullable(arenas.get(name.toLowerCase(Locale.ROOT))); }

    public Collection<Arena> arenas() { return arenas.values(); }

    public Arena create(String name) {
        Arena a = new Arena(name.toLowerCase(Locale.ROOT));
        arenas.put(a.name, a);
        setDirty();
        return a;
    }

    public boolean delete(String name) {
        boolean removed = arenas.remove(name.toLowerCase(Locale.ROOT)) != null;
        if (removed) setDirty();
        return removed;
    }

    public Optional<Spawn> lobby() { return Optional.ofNullable(lobby); }

    public void setLobby(Spawn s) {
        lobby = s;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        arenas.values().forEach(a -> list.add(a.save()));
        tag.put("arenas", list);
        if (lobby != null) tag.put("lobby", lobby.save());
        return tag;
    }

    private static ArenaStore load(CompoundTag tag, HolderLookup.Provider registries) {
        ArenaStore s = new ArenaStore();
        for (Tag t : tag.getList("arenas", Tag.TAG_COMPOUND)) {
            Arena a = Arena.load((CompoundTag) t);
            s.arenas.put(a.name, a);
        }
        if (tag.contains("lobby")) s.lobby = Spawn.load(tag.getCompound("lobby"));
        return s;
    }
}
