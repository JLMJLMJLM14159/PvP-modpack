package com.breachpoint.arena;

import com.breachpoint.core.ArenaShape;
import com.breachpoint.core.Side;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class Arena {
    public final String name;
    public final EnumMap<Side, List<Spawn>> spawns = new EnumMap<>(Side.class);
    public final Map<String, Box> sites = new TreeMap<>();
    public final EnumMap<Side, Box> buyZones = new EnumMap<>(Side.class);
    public Box bounds;

    public Arena(String name) {
        this.name = name;
        for (Side s : Side.values()) spawns.put(s, new ArrayList<>());
    }

    public ArenaShape shape() {
        return new ArenaShape(spawns.get(Side.ATTACKERS).size(), spawns.get(Side.DEFENDERS).size(),
                Set.copyOf(sites.keySet()), buyZones.isEmpty() ? Set.of() : EnumSet.copyOf(buyZones.keySet()), bounds != null);
    }

    /** The site the position is in, if any. */
    public Optional<String> siteAt(Vec3 p) {
        return sites.entrySet().stream().filter(e -> e.getValue().contains(p)).map(Map.Entry::getKey).findFirst();
    }

    public boolean inBounds(Vec3 p) { return bounds == null || bounds.contains(p); }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("name", name);
        for (Side s : Side.values()) {
            ListTag l = new ListTag();
            spawns.get(s).forEach(sp -> l.add(sp.save()));
            t.put("spawns_" + s.name().toLowerCase(Locale.ROOT), l);
            if (buyZones.containsKey(s)) t.put("buyzone_" + s.name().toLowerCase(Locale.ROOT), buyZones.get(s).save());
        }
        CompoundTag st = new CompoundTag();
        sites.forEach((k, v) -> st.put(k, v.save()));
        t.put("sites", st);
        if (bounds != null) t.put("bounds", bounds.save());
        return t;
    }

    public static Arena load(CompoundTag t) {
        Arena a = new Arena(t.getString("name"));
        for (Side s : Side.values()) {
            String key = s.name().toLowerCase(Locale.ROOT);
            for (Tag e : t.getList("spawns_" + key, Tag.TAG_COMPOUND)) a.spawns.get(s).add(Spawn.load((CompoundTag) e));
            if (t.contains("buyzone_" + key)) a.buyZones.put(s, Box.load(t.getCompound("buyzone_" + key)));
        }
        CompoundTag st = t.getCompound("sites");
        for (String k : st.getAllKeys()) a.sites.put(k, Box.load(st.getCompound(k)));
        if (t.contains("bounds")) a.bounds = Box.load(t.getCompound("bounds"));
        return a;
    }
}
