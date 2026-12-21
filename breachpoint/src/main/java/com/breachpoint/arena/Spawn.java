package com.breachpoint.arena;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

public record Spawn(Vec3 pos, float yaw) {
    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putDouble("x", pos.x);
        t.putDouble("y", pos.y);
        t.putDouble("z", pos.z);
        t.putFloat("yaw", yaw);
        return t;
    }

    public static Spawn load(CompoundTag t) {
        return new Spawn(new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z")), t.getFloat("yaw"));
    }
}
