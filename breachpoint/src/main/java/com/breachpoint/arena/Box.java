package com.breachpoint.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A block box, both corners included. */
public record Box(BlockPos min, BlockPos max) {
    public static Box of(BlockPos a, BlockPos b) {
        return new Box(new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ())),
                new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ())));
    }

    public boolean contains(Vec3 p) {
        return p.x >= min.getX() && p.x < max.getX() + 1 && p.y >= min.getY() && p.y < max.getY() + 1
                && p.z >= min.getZ() && p.z < max.getZ() + 1;
    }

    public AABB aabb() { return new AABB(Vec3.atLowerCornerOf(min), Vec3.atLowerCornerOf(max).add(1, 1, 1)); }

    public Vec3 center() { return aabb().getCenter(); }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.put("min", NbtUtils.writeBlockPos(min));
        t.put("max", NbtUtils.writeBlockPos(max));
        return t;
    }

    public static Box load(CompoundTag t) {
        return of(NbtUtils.readBlockPos(t, "min").orElse(BlockPos.ZERO), NbtUtils.readBlockPos(t, "max").orElse(BlockPos.ZERO));
    }
}
