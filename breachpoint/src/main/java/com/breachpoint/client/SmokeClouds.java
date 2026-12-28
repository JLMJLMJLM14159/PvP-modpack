package com.breachpoint.client;

import com.breachpoint.net.HudSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws the smoke clouds the server lists in the HUD sync: thick, always-visible particles filling each sphere
 * (always-visible: not thinned by the particle setting or by distance, so nobody sees through a smoke).
 * A new smoke blooms out over 1.2 s; in its last 2 s it thins and drifts up as it clears.
 */
final class SmokeClouds {
    private SmokeClouds() {}

    static final int PER_TICK = 22;
    static final long BLOOM_MS = 1200, LIFE_MS = 15_000, FADE_MS = 2000;
    /** When this client first saw each smoke (by position). */
    private static final Map<Long, Long> firstSeen = new HashMap<>();

    static long key(HudSyncPayload.Smoke s) {
        return Math.round(s.x() * 4) * 73_856_093L ^ Math.round(s.y() * 4) * 19_349_663L ^ Math.round(s.z() * 4) * 83_492_791L;
    }

    static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { firstSeen.clear(); return; }
        if (mc.isPaused()) return;
        RandomSource r = mc.level.getRandom();
        long now = System.currentTimeMillis();
        Map<Long, Long> seen = new HashMap<>();
        for (HudSyncPayload.Smoke s : ClientState.hud.smokes()) {
            long k = key(s);
            long born = firstSeen.getOrDefault(k, now);
            seen.put(k, born);
            long age = now - born;
            double grow = Math.min(1, 0.25 + 0.75 * age / (double) BLOOM_MS);
            grow = 1 - (1 - grow) * (1 - grow); // ease out
            long left = LIFE_MS - age;
            double density = left < FADE_MS ? Math.max(0.15, left / (double) FADE_MS) : 1;
            int n = (int) Math.round(PER_TICK * density * (age < BLOOM_MS ? 1.6 : 1));
            double radius = s.radius() * 0.9 * grow;
            for (int i = 0; i < n; i++) {
                Vec3 o;
                do { o = new Vec3(r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1); } while (o.lengthSqr() > 1);
                Vec3 at = new Vec3(s.x(), s.y(), s.z()).add(o.scale(radius));
                double out = age < BLOOM_MS ? 0.03 : 0.004;
                double up = density < 1 ? 0.02 : 0.0015;
                mc.level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, at.x, at.y, at.z,
                        o.x * out + (r.nextDouble() - 0.5) * 0.01, up + o.y * out * 0.5, o.z * out + (r.nextDouble() - 0.5) * 0.01);
            }
        }
        firstSeen.clear();
        firstSeen.putAll(seen);
    }
}
