package com.breachpoint.client;

import com.breachpoint.net.HudSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Draws the smoke clouds the server lists in the HUD sync: thick, always-visible particles filling each sphere
 * (always-visible: not thinned by the particle setting or by distance, so nobody sees through a smoke).
 */
final class SmokeClouds {
    private SmokeClouds() {}

    static final int PER_TICK = 18;

    static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        RandomSource r = mc.level.getRandom();
        for (HudSyncPayload.Smoke s : ClientState.hud.smokes()) {
            for (int i = 0; i < PER_TICK; i++) {
                Vec3 o;
                do { o = new Vec3(r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1); } while (o.lengthSqr() > 1);
                Vec3 at = new Vec3(s.x(), s.y(), s.z()).add(o.scale(s.radius() * 0.9));
                mc.level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, at.x, at.y, at.z,
                        (r.nextDouble() - 0.5) * 0.01, 0.0015, (r.nextDouble() - 0.5) * 0.01);
            }
        }
    }
}
