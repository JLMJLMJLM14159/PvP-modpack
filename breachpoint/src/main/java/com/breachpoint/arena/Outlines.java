package com.breachpoint.arena;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Shows a box's edges with particles for a few seconds after it is set, so the operator can see it. */
public final class Outlines {
    private record Shown(ServerLevel level, AABB box, Vector3f colour, int[] ticksLeft) {}

    private static final List<Shown> SHOWN = new ArrayList<>();

    private Outlines() {}

    public static void show(ServerLevel level, Box box, int rgb) {
        SHOWN.add(new Shown(level, box.aabb(), new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), new int[]{200}));
    }

    public static void tick() {
        for (Iterator<Shown> it = SHOWN.iterator(); it.hasNext(); ) {
            Shown s = it.next();
            if (--s.ticksLeft()[0] <= 0) { it.remove(); continue; }
            if (s.ticksLeft()[0] % 10 != 0) continue;
            DustParticleOptions dust = new DustParticleOptions(s.colour(), 0.8f);
            AABB b = s.box();
            double[] xs = {b.minX, b.maxX}, ys = {b.minY, b.maxY}, zs = {b.minZ, b.maxZ};
            for (double y : ys) for (double z : zs) line(s.level(), dust, b.minX, y, z, b.maxX, y, z);
            for (double x : xs) for (double z : zs) line(s.level(), dust, x, b.minY, z, x, b.maxY, z);
            for (double x : xs) for (double y : ys) line(s.level(), dust, x, y, b.minZ, x, y, b.maxZ);
        }
    }

    private static void line(ServerLevel l, DustParticleOptions p, double x1, double y1, double z1, double x2, double y2, double z2) {
        double len = Math.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1) + (z2 - z1) * (z2 - z1));
        int n = Math.max(1, (int) Math.min(len * 2, 400));
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            l.sendParticles(p, x1 + (x2 - x1) * t, y1 + (y2 - y1) * t, z1 + (z2 - z1) * t, 1, 0, 0, 0, 0);
        }
    }
}
