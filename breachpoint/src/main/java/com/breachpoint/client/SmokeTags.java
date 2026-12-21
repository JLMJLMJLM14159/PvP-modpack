package com.breachpoint.client;

import com.breachpoint.net.HudSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;

/** Hides player name tags inside a smoke cloud, or seen through one. */
final class SmokeTags {
    private SmokeTags() {}

    static void onNameTag(RenderNameTagEvent e) {
        if (!(e.getEntity() instanceof Player target)) return;
        var smokes = ClientState.hud.smokes();
        if (smokes.isEmpty()) return;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 tag = target.position().add(0, target.getBbHeight() + 0.5, 0);
        for (HudSyncPayload.Smoke s : smokes) {
            if (hidden(eye, tag, new Vec3(s.x(), s.y(), s.z()), s.radius())) {
                e.setCanRender(TriState.FALSE);
                return;
            }
        }
    }

    /** True when the tag is inside the sphere, or the line from the eye to the tag passes through it. */
    static boolean hidden(Vec3 eye, Vec3 tag, Vec3 centre, double r) {
        if (tag.distanceToSqr(centre) < r * r) return true;
        Vec3 d = tag.subtract(eye);
        double len2 = d.lengthSqr();
        if (len2 < 1e-6) return false;
        double t = Math.max(0, Math.min(1, centre.subtract(eye).dot(d) / len2));
        return eye.add(d.scale(t)).distanceToSqr(centre) < r * r;
    }
}
